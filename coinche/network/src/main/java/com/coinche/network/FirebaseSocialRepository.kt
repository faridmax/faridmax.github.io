package com.coinche.network

import com.coinche.domain.multiplayer.FriendCode
import com.coinche.domain.multiplayer.GameInvite
import com.coinche.domain.multiplayer.MultiplayerError
import com.coinche.domain.multiplayer.MultiplayerRepository
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.PlayerProfile
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.SocialRepository
import com.coinche.domain.multiplayer.TokenRules
import com.coinche.protocol.DbPaths
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await

/** Profil, jetons et amis sur la Realtime Database. La connexion anonyme est celle de [multiplayer]. */
class FirebaseSocialRepository(
    private val multiplayer: MultiplayerRepository,
    private val databaseProvider: () -> FirebaseDatabase = { FirebaseDatabase.getInstance() },
) : SocialRepository {

    private val db by lazy(databaseProvider)

    private suspend fun me(): String = multiplayer.signIn().getOrThrow().value

    override suspend fun publishProfile(name: String, avatar: Int, stars: Int): Result<PlayerProfile> = call {
        val me = me()
        if (!ref(DbPaths.tokens(me)).get().await().exists()) {
            try {
                ref(DbPaths.tokens(me)).setValue(TokenRules.INITIAL).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // L'arbitre l'a créé entre-temps : rien à faire.
            }
        }
        val known = ref(DbPaths.profile(me) + "/friendCode").get().await().getValue(String::class.java)
        val code = known ?: claimFriendCode(me)
        val clean = name.trim().take(20).ifBlank { "Joueur" }
        ref(DbPaths.profile(me)).setValue(
            mapOf("name" to clean, "avatar" to avatar, "stars" to stars, "friendCode" to code),
        ).await()
        PlayerProfile(PlayerId(me), clean, avatar, stars, code)
    }

    private suspend fun claimFriendCode(me: String): String {
        repeat(5) {
            val code = FriendCode.random()
            if (!ref(DbPaths.friendCode(code)).get().await().exists()) {
                ref(DbPaths.friendCode(code)).setValue(me).await()
                return code
            }
        }
        throw MultiplayerError.Rejected("Impossible de créer un code ami, réessayez")
    }

    override suspend fun profile(id: PlayerId): PlayerProfile? = try {
        ref(DbPaths.profile(id.value)).get().await().toProfile(id)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    override fun observeTokens(): Flow<Int?> =
        observe { DbPaths.tokens(it) }.map { it?.getValue(Long::class.java)?.toInt() }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeFriends(): Flow<List<PlayerProfile>> =
        observe { DbPaths.friends(it) }.mapLatest { profiles(it) }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeRequests(): Flow<List<PlayerProfile>> =
        observe { DbPaths.friendRequests(it) }.mapLatest { profiles(it) }

    override fun observeInvites(): Flow<List<GameInvite>> = observe { DbPaths.invites(it) }.map { snap ->
        (snap?.children ?: emptyList()).mapNotNull { child ->
            val from = child.key ?: return@mapNotNull null
            val code = child.child("code").getValue(String::class.java)?.let(RoomCode::parse) ?: return@mapNotNull null
            GameInvite(
                from = PlayerId(from),
                name = child.child("name").getValue(String::class.java) ?: "Un ami",
                code = code,
                sentAt = child.child("sentAt").getValue(Long::class.java) ?: 0L,
            )
        }
    }

    private suspend fun profiles(snap: DataSnapshot?): List<PlayerProfile> =
        (snap?.children ?: emptyList()).mapNotNull { c -> c.key?.let { profile(PlayerId(it)) } }.sortedBy { it.name.lowercase() }

    override suspend fun requestFriend(friendCode: String): Result<Unit> = call {
        val me = me()
        val code = FriendCode.parse(friendCode)
            ?: throw MultiplayerError.Rejected("Le code ami fait ${FriendCode.LENGTH} lettres ou chiffres")
        val target = ref(DbPaths.friendCode(code)).get().await().getValue(String::class.java)
            ?: throw MultiplayerError.Rejected("Aucun joueur avec ce code ami")
        if (target == me) throw MultiplayerError.Rejected("C'est votre propre code ami")
        if (ref(DbPaths.friends(me)).get().await().hasChild(target)) throw MultiplayerError.Rejected("Vous êtes déjà amis")
        if (ref(DbPaths.friendRequests(me)).get().await().hasChild(target)) {
            befriend(me, target) // l'autre avait déjà envoyé une demande
        } else {
            ref(DbPaths.friendRequests(target) + "/$me").setValue(ServerValue.TIMESTAMP).await()
        }
    }

    override suspend fun acceptFriend(id: PlayerId): Result<Unit> = call { befriend(me(), id.value) }

    private suspend fun befriend(me: String, other: String) {
        db.reference.updateChildren(
            mapOf(
                DbPaths.friends(me) + "/$other" to true,
                DbPaths.friends(other) + "/$me" to true,
                DbPaths.friendRequests(me) + "/$other" to null,
            ),
        ).await()
    }

    override suspend fun declineFriend(id: PlayerId): Result<Unit> = call {
        ref(DbPaths.friendRequests(me()) + "/${id.value}").removeValue().await()
    }

    override suspend fun removeFriend(id: PlayerId): Result<Unit> = call {
        val me = me()
        db.reference.updateChildren(
            mapOf(DbPaths.friends(me) + "/${id.value}" to null, DbPaths.friends(id.value) + "/$me" to null),
        ).await()
    }

    override suspend fun invite(friend: PlayerId, code: RoomCode, myName: String): Result<Unit> = call {
        ref(DbPaths.invites(friend.value) + "/${me()}").setValue(
            mapOf(
                "name" to myName.trim().take(20).ifBlank { "Joueur" },
                "code" to code.value,
                "sentAt" to ServerValue.TIMESTAMP,
            ),
        ).await()
    }

    override suspend fun dismissInvite(from: PlayerId): Result<Unit> = call {
        ref(DbPaths.invites(me()) + "/${from.value}").removeValue().await()
    }

    /** Suit un nœud de MON compte ; émet null s'il est illisible. Réessaie tant que la connexion échoue. */
    private fun observe(path: (uid: String) -> String): Flow<DataSnapshot?> = callbackFlow {
        var uid = multiplayer.signIn().getOrNull()?.value
        while (uid == null) {
            trySend(null)
            delay(RETRY_MS)
            uid = multiplayer.signIn().getOrNull()?.value
        }
        val ref = ref(path(uid))
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    private fun DataSnapshot.toProfile(id: PlayerId): PlayerProfile? {
        val name = child("name").getValue(String::class.java) ?: return null
        return PlayerProfile(
            id = id,
            name = name,
            avatar = child("avatar").getValue(Long::class.java)?.toInt() ?: 0,
            stars = child("stars").getValue(Long::class.java)?.toInt() ?: 1,
            friendCode = child("friendCode").getValue(String::class.java).orEmpty(),
        )
    }

    private fun ref(path: String) = db.getReference(path)

    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: MultiplayerError) {
        Result.failure(e)
    } catch (e: Exception) {
        val denied = e.message.orEmpty().contains("permission", ignoreCase = true)
        Result.failure(if (denied) MultiplayerError.Rejected("Action refusée par le serveur") else MultiplayerError.Network(e))
    }

    private companion object {
        const val RETRY_MS = 20_000L
    }
}
