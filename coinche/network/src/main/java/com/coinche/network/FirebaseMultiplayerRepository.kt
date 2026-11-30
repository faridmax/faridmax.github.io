package com.coinche.network

import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.Seat
import com.coinche.domain.multiplayer.MultiplayerError
import com.coinche.domain.multiplayer.MultiplayerRepository
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.Room
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomState
import com.coinche.domain.multiplayer.RoomStatus
import com.coinche.domain.multiplayer.VoiceMessage
import com.coinche.domain.rules.GameRules
import com.coinche.protocol.DbPaths
import com.coinche.protocol.dto.ActionDto
import com.coinche.protocol.dto.HandDto
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.MetaDto
import com.coinche.protocol.dto.PresenceDto
import com.coinche.protocol.dto.PublicStateDto
import com.coinche.protocol.dto.RejectionDto
import com.coinche.protocol.dto.SeatDto
import com.coinche.protocol.dto.UserRoomDto
import com.coinche.protocol.mapper.RoomMapper
import com.coinche.protocol.mapper.RoomStateAssembler
import android.util.Base64
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.random.Random

/**
 * Implémentation Firebase de [MultiplayerRepository].
 *
 * - Auth anonyme : un `uid` stable par installation, sans inscription.
 * - Le client n'écrit que ce que les règles autorisent : sa fiche de membre, son siège en lobby, sa présence,
 *   et des **intentions** (`rooms/{code}/actions/…`). L'état de jeu est écrit par l'arbitre serveur.
 * - [observeRoomState] : `callbackFlow` sur le salon, la présence et la main privée de MON siège.
 *
 * Les instances Firebase sont obtenues paresseusement : sans `google-services.json`, l'appli fonctionne
 * hors ligne et chaque appel en ligne échoue proprement avec [MultiplayerError.NotSignedIn].
 */
class FirebaseMultiplayerRepository(
    private val authProvider: () -> FirebaseAuth = { FirebaseAuth.getInstance() },
    private val databaseProvider: () -> FirebaseDatabase = { FirebaseDatabase.getInstance() },
    private val random: Random = Random.Default,
) : MultiplayerRepository {

    private val auth by lazy(authProvider)
    private val db by lazy(databaseProvider)

    /** Dernier état de partie observé par salon : version courante et siège, pour signer les intentions. */
    private val latestGame = ConcurrentHashMap<RoomCode, RoomState.InGame>()

    override val currentPlayer: PlayerId?
        get() = runCatching { auth.currentUser?.uid?.let(::PlayerId) }.getOrNull()

    // ==================================================================================== Connexion

    override suspend fun signIn(): Result<PlayerId> = call { requirePlayer() }

    private suspend fun requirePlayer(): PlayerId {
        val auth = try {
            auth
        } catch (e: IllegalStateException) {
            throw MultiplayerError.NotSignedIn() // Firebase non configuré (google-services.json absent)
        }
        auth.currentUser?.uid?.let { return PlayerId(it) }
        val user = auth.signInAnonymously().await().user ?: throw MultiplayerError.NotSignedIn()
        return PlayerId(user.uid)
    }

    override suspend fun lastRoom(): RoomCode? = runCatching {
        val me = requirePlayer()
        val dto = ref(DbPaths.userRoom(me)).get().await().getValue(UserRoomDto::class.java) ?: return null
        RoomCode.parse(dto.code)
    }.getOrNull()

    // ==================================================================================== Salon

    override suspend fun createRoom(playerName: String, rules: GameRules): Result<RoomCode> = call {
        val me = requirePlayer()
        repeat(CODE_ATTEMPTS) {
            val code = RoomCode.random(random)
            // Les règles n'autorisent la création que si le salon n'existe pas : un code déjà pris est refusé.
            val created = try {
                ref(DbPaths.meta(code)).setValue(metaWrite(code, me, rules)).await()
                true
            } catch (e: Exception) {
                if (e.isPermissionDenied()) false else throw e
            }
            if (created) {
                writeMembership(code, me, playerName)
                return@call code
            }
        }
        throw MultiplayerError.RoomCodeCollision()
    }

    override suspend fun joinRoom(code: RoomCode, playerName: String): Result<Room> = call {
        val me = requirePlayer()
        try {
            writeMembership(code, me, playerName)
        } catch (e: Exception) {
            // Refusé par les règles : salon inexistant, ou partie commencée sans y être déjà inscrit.
            if (e.isPermissionDenied()) throw MultiplayerError.RoomNotFound(code) else throw e
        }
        readRoom(code)
    }

    override suspend fun selectSeat(code: RoomCode, seat: Seat?): Result<Unit> = call {
        val me = requirePlayer()
        val room = readRoom(code)
        if (room.status != RoomStatus.LOBBY) throw MultiplayerError.GameAlreadyStarted(code)
        val current = room.seatOf(me)
        if (seat == current) return@call
        val name = room.members.firstOrNull { it.playerId == me }?.name ?: "Joueur"

        // On prend d'abord la nouvelle place (transaction : échoue si quelqu'un l'a prise entre-temps)…
        if (seat != null) {
            val claimed = transaction(ref(DbPaths.seat(code, seat))) { data ->
                if (data.value != null) {
                    false
                } else {
                    data.value = seatWrite(me, name)
                    true
                }
            }
            if (!claimed) throw MultiplayerError.SeatTaken(seat)
        }
        // … puis on libère l'ancienne : on n'est jamais sans place en cas d'échec.
        if (current != null) ref(DbPaths.seat(code, current)).removeValue().await()
    }

    override suspend fun startGame(code: RoomCode, fillWithBots: Boolean): Result<Unit> = call {
        val me = requirePlayer()
        val room = readRoom(code)
        if (room.hostId != me) throw MultiplayerError.NotHost()
        if (room.seatOf(me) == null) throw MultiplayerError.NotSeated()
        if (room.status != RoomStatus.LOBBY) throw MultiplayerError.GameAlreadyStarted(code)
        writeAction(code, DbPaths.START_ACTION_KEY, RoomMapper.startAction(me, fillWithBots, now = 0))
    }

    override suspend fun leaveRoom(code: RoomCode): Result<Unit> = call {
        val me = requirePlayer()
        latestGame.remove(code)
        val room = runCatching { readRoom(code) }.getOrNull() ?: return@call
        if (room.status == RoomStatus.LOBBY) {
            room.seatOf(me)?.let { ref(DbPaths.seat(code, it)).removeValue().await() }
            ref(DbPaths.member(code, me)).removeValue().await()
            ref(DbPaths.userRoom(me)).removeValue().await()
        } else {
            // En pleine partie : on se déclare hors ligne, l'arbitre confie la place à un bot.
            // La fiche de membre est conservée : on pourra revenir reprendre sa place.
            ref(DbPaths.presence(code, me)).setValue(presenceWrite(online = false)).await()
        }
    }

    // ==================================================================================== Partie

    override suspend fun placeBid(code: RoomCode, action: BidAction): Result<Unit> = call {
        val (me, seat, version) = gameContext(code)
        writeAction(code, DbPaths.actionKey(version, seat), RoomMapper.bidAction(me, seat, version, action, now = 0))
    }

    override suspend fun playCard(code: RoomCode, card: Card): Result<Unit> = call {
        val (me, seat, version) = gameContext(code)
        writeAction(code, DbPaths.actionKey(version, seat), RoomMapper.playAction(me, seat, version, card, now = 0))
    }

    override suspend fun declareAnnouncements(code: RoomCode): Result<Unit> = call {
        val (me, seat, version) = gameContext(code)
        writeAction(code, DbPaths.actionKey(version, seat), RoomMapper.declareAction(me, seat, version, now = 0))
    }

    private data class GameContext(val me: PlayerId, val seat: Seat, val stateVersion: Long)

    /** Siège et version d'état courants : depuis l'observation en cours, sinon lecture ponctuelle. */
    private suspend fun gameContext(code: RoomCode): GameContext {
        val me = requirePlayer()
        latestGame[code]?.let { game ->
            val seat = game.mySeat ?: throw MultiplayerError.NotSeated()
            return GameContext(me, seat, game.stateVersion)
        }
        val room = readRoom(code)
        val seat = room.seatOf(me) ?: throw MultiplayerError.NotSeated()
        val version = ref(DbPaths.public(code) + "/stateVersion").get().await().getValue(Long::class.java)
            ?: throw MultiplayerError.Rejected("La partie n'a pas encore commencé")
        return GameContext(me, seat, version)
    }

    private suspend fun writeAction(code: RoomCode, key: String, action: ActionDto) {
        try {
            ref(DbPaths.action(code, key)).setValue(actionWrite(action)).await()
        } catch (e: Exception) {
            if (!e.isPermissionDenied()) throw e
            // Refus des règles : pas son tour, état périmé, ou intention déjà envoyée pour cet état.
            val game = latestGame[code]
            throw when {
                action.type == ActionDto.START -> MultiplayerError.NotHost()
                game != null && !game.isMyTurn && action.type != ActionDto.DECLARE -> MultiplayerError.NotYourTurn()
                else -> MultiplayerError.StaleState()
            }
        }
    }

    // ==================================================================================== Temps réel

    override fun observeRoomState(code: RoomCode): Flow<RoomState> = callbackFlow {
        val me = try {
            requirePlayer()
        } catch (e: Exception) {
            trySend(RoomState.Closed(e as? MultiplayerError ?: MultiplayerError.Network(e)))
            close()
            return@callbackFlow
        }
        trySend(RoomState.Connecting)

        var meta: MetaDto? = null
        var seats: Map<String, SeatDto> = emptyMap()
        var members: Map<String, MemberDto> = emptyMap()
        var public: PublicStateDto? = null
        var rejections: Map<String, RejectionDto> = emptyMap()
        var presence: Map<String, PresenceDto> = emptyMap()
        var myHand: HandDto? = null
        var roomLoaded = false

        fun emitState() {
            if (!roomLoaded) return
            val state = try {
                RoomStateAssembler.assemble(code, me, meta, seats, members, presence, public, myHand, rejections)
            } catch (e: Exception) {
                RoomState.Closed(MultiplayerError.Rejected("Données de partie illisibles : ${e.message}"))
            }
            if (state is RoomState.InGame) latestGame[code] = state else latestGame.remove(code)
            trySend(state)
        }

        // --- Ma main privée : l'écouteur suit mon siège (qui peut changer en lobby).
        var handSeat: Seat? = null
        var handRef: DatabaseReference? = null
        val handListener = valueListener(
            onData = { snap -> myHand = snap.getValue(HandDto::class.java); emitState() },
            onError = { myHand = null; emitState() },
        )
        fun followHand() {
            val seat = seats.entries.firstOrNull { it.value.uid == me.value }?.key?.let(Seat::valueOf)
            if (seat == handSeat) return
            handRef?.removeEventListener(handListener)
            handSeat = seat
            myHand = null
            handRef = seat?.let { ref(DbPaths.hand(code, it)) }?.also { it.addValueEventListener(handListener) }
        }

        // --- Le salon entier (meta, sièges, membres, état public, refus).
        val roomRef = ref(DbPaths.room(code))
        val roomListener = valueListener(
            onData = { snap ->
                if (!snap.exists()) {
                    trySend(RoomState.Closed(MultiplayerError.RoomNotFound(code)))
                    close()
                } else {
                    meta = snap.child("meta").getValue(MetaDto::class.java)
                    seats = snap.child("seats").mapChildren(SeatDto::class.java)
                    members = snap.child("members").mapChildren(MemberDto::class.java)
                    public = snap.child("public").takeIf { it.exists() }?.getValue(PublicStateDto::class.java)
                    rejections = snap.child("rejections").mapChildren(RejectionDto::class.java)
                    roomLoaded = true
                    followHand()
                    emitState()
                }
            },
            onError = { error ->
                // Lecture refusée : on n'est pas (ou plus) membre de ce salon.
                trySend(RoomState.Closed(MultiplayerError.RoomNotFound(code)))
                close(error.toException())
            },
        )
        roomRef.addValueEventListener(roomListener)

        // --- Présence des membres (pastilles en ligne / hors ligne).
        val presenceRef = ref(DbPaths.presence(code))
        val presenceListener = valueListener(
            onData = { snap -> presence = snap.mapChildren(PresenceDto::class.java); emitState() },
            onError = { },
        )
        presenceRef.addValueEventListener(presenceListener)

        // --- MA présence : en ligne tant que la connexion tient ; onDisconnect() bascule hors ligne côté serveur.
        val myPresenceRef = ref(DbPaths.presence(code, me))
        val connectedRef = db.getReference(".info/connected")
        val connectedListener = valueListener(
            onData = { snap ->
                if (snap.getValue(Boolean::class.java) == true) {
                    myPresenceRef.onDisconnect().setValue(presenceWrite(online = false))
                    myPresenceRef.setValue(presenceWrite(online = true))
                }
            },
            onError = { },
        )
        connectedRef.addValueEventListener(connectedListener)

        awaitClose {
            roomRef.removeEventListener(roomListener)
            presenceRef.removeEventListener(presenceListener)
            connectedRef.removeEventListener(connectedListener)
            handRef?.removeEventListener(handListener)
            myPresenceRef.setValue(presenceWrite(online = false))
            latestGame.remove(code)
        }
    }

    // ==================================================================================== Messages vocaux

    override suspend fun sendVoice(code: RoomCode, audio: ByteArray): Result<Unit> = call {
        val me = requirePlayer()
        require(audio.isNotEmpty() && audio.size <= VoiceMessage.MAX_AUDIO_BYTES) { "Message vocal trop long" }
        val name = runCatching {
            ref(DbPaths.member(code, me) + "/name").get().await().getValue(String::class.java)
        }.getOrNull() ?: "Joueur"
        val payload = mapOf(
            "name" to name,
            "audio" to Base64.encodeToString(audio, Base64.NO_WRAP),
            "sentAt" to ServerValue.TIMESTAMP,
        )
        try {
            ref(DbPaths.voice(code, me)).setValue(payload).await()
        } catch (e: Exception) {
            // Refus des règles : message précédent trop récent (anti-spam).
            if (e.isPermissionDenied()) throw MultiplayerError.Rejected("Attendez quelques secondes entre deux messages vocaux") else throw e
        }
    }

    override fun observeVoice(code: RoomCode): Flow<VoiceMessage> = callbackFlow {
        val me = try {
            requirePlayer()
        } catch (e: Exception) {
            close()
            return@callbackFlow
        }
        // Heure serveur estimée : les messages déjà présents à l'ouverture (anciens) ne sont pas rejoués.
        var serverOffset = 0L
        val offsetRef = db.getReference(".info/serverTimeOffset")
        val offsetListener = valueListener(onData = { serverOffset = it.getValue(Long::class.java) ?: 0L }, onError = { })
        offsetRef.addValueEventListener(offsetListener)
        val openedAt = System.currentTimeMillis()
        val lastSeen = HashMap<String, Long>()

        fun handle(snap: DataSnapshot) {
            val uid = snap.key ?: return
            if (uid == me.value) return
            val sentAt = snap.child("sentAt").getValue(Long::class.java) ?: return
            val audio = snap.child("audio").getValue(String::class.java) ?: return
            if (sentAt <= (lastSeen[uid] ?: 0L)) return
            lastSeen[uid] = sentAt
            if (sentAt < openedAt + serverOffset - STALE_VOICE_MS) return
            val bytes = runCatching { Base64.decode(audio, Base64.NO_WRAP) }.getOrNull() ?: return
            val name = snap.child("name").getValue(String::class.java) ?: "Joueur"
            trySend(VoiceMessage(PlayerId(uid), name, bytes, sentAt))
        }

        val voiceRef = ref(DbPaths.voice(code))
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) = handle(snapshot)
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = handle(snapshot)
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) = Unit
        }
        voiceRef.addChildEventListener(listener)
        awaitClose {
            voiceRef.removeEventListener(listener)
            offsetRef.removeEventListener(offsetListener)
        }
    }

    // ==================================================================================== Écritures (horodatage serveur)

    /** Toutes les dates écrites par le client viennent du serveur (les règles exigent `<= now`). */
    private fun metaWrite(code: RoomCode, me: PlayerId, rules: GameRules): Map<String, Any?> {
        val meta = RoomMapper.newMeta(code, me, rules, now = 0)
        return mapOf(
            "code" to meta.code, "hostUid" to meta.hostUid, "status" to meta.status,
            "createdAt" to ServerValue.TIMESTAMP, "rules" to meta.rules,
        )
    }

    private suspend fun writeMembership(code: RoomCode, me: PlayerId, name: String) {
        val clean = name.trim().take(20).ifBlank { "Joueur" }
        ref(DbPaths.member(code, me)).setValue(mapOf("name" to clean, "joinedAt" to ServerValue.TIMESTAMP)).await()
        ref(DbPaths.userRoom(me)).setValue(mapOf("code" to code.value, "joinedAt" to ServerValue.TIMESTAMP)).await()
    }

    private fun seatWrite(me: PlayerId, name: String): Map<String, Any?> = mapOf(
        "uid" to me.value, "name" to name, "botControlled" to false, "connected" to true,
        "claimedAt" to ServerValue.TIMESTAMP,
    )

    private fun presenceWrite(online: Boolean) = mapOf("online" to online, "lastChanged" to ServerValue.TIMESTAMP)

    private fun actionWrite(a: ActionDto): Map<String, Any?> = buildMap {
        put("uid", a.uid)
        put("type", a.type)
        a.seat?.let { put("seat", it) }
        a.stateVersion?.let { put("stateVersion", it) }
        put("createdAt", ServerValue.TIMESTAMP)
        a.fillWithBots?.let { put("fillWithBots", it) }
        a.bidType?.let { put("bidType", it) }
        a.level?.let { put("level", it) }
        a.mode?.let { put("mode", it) }
        a.card?.let { put("card", it) }
    }

    // ==================================================================================== Utilitaires

    private fun ref(path: String): DatabaseReference = db.getReference(path)

    private suspend fun readRoom(code: RoomCode): Room {
        val snap = try {
            ref(DbPaths.room(code)).get().await()
        } catch (e: Exception) {
            if (e.isPermissionDenied()) throw MultiplayerError.RoomNotFound(code) else throw e
        }
        val meta = snap.child("meta").getValue(MetaDto::class.java) ?: throw MultiplayerError.RoomNotFound(code)
        val presence = runCatching { ref(DbPaths.presence(code)).get().await().mapChildren(PresenceDto::class.java) }
            .getOrDefault(emptyMap())
        return RoomMapper.room(
            code, meta,
            snap.child("seats").mapChildren(SeatDto::class.java),
            snap.child("members").mapChildren(MemberDto::class.java),
            presence,
        )
    }

    /** Transaction RTDB : [mutate] renvoie false pour abandonner. Renvoie true si validée. */
    private suspend fun transaction(ref: DatabaseReference, mutate: (MutableData) -> Boolean): Boolean =
        suspendCancellableCoroutine { cont ->
            ref.runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result =
                    if (mutate(currentData)) Transaction.success(currentData) else Transaction.abort()

                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                    if (error != null && error.code != DatabaseError.PERMISSION_DENIED) {
                        cont.resumeWith(Result.failure(MultiplayerError.Network(error.toException())))
                    } else {
                        cont.resume(committed && error == null)
                    }
                }
            })
        }

    /** Exécute un appel et range l'échec dans une [MultiplayerError]. */
    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: MultiplayerError) {
        Result.failure(e)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(if (e.isPermissionDenied()) MultiplayerError.Rejected("Action refusée") else MultiplayerError.Network(e))
    }

    private fun Throwable.isPermissionDenied(): Boolean =
        (this is DatabaseException || cause is DatabaseException || this is com.google.firebase.FirebaseException) &&
            (message ?: cause?.message).orEmpty().contains("permission", ignoreCase = true)

    private fun valueListener(onData: (DataSnapshot) -> Unit, onError: (DatabaseError) -> Unit) =
        object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) = onData(snapshot)
            override fun onCancelled(error: DatabaseError) = onError(error)
        }

    private fun <T> DataSnapshot.mapChildren(type: Class<T>): Map<String, T> =
        children.mapNotNull { child -> child.key?.let { key -> child.getValue(type)?.let { key to it } } }.toMap()

    private companion object {
        const val CODE_ATTEMPTS = 5

        /** Un message vocal plus vieux que cela à l'ouverture du salon n'est pas joué. */
        const val STALE_VOICE_MS = 5_000L
    }
}
