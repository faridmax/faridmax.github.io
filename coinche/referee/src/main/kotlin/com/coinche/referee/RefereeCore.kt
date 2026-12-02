package com.coinche.referee

import com.coinche.domain.ai.BotLevel
import com.coinche.domain.ai.BotNames
import com.coinche.domain.ai.CoincheBot
import com.coinche.domain.engine.Dealer
import com.coinche.domain.engine.GameAction
import com.coinche.domain.engine.GameEvent
import com.coinche.domain.engine.GameReducer
import com.coinche.domain.engine.ReduceResult
import com.coinche.domain.engine.viewFor
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Player
import com.coinche.domain.model.PlayerType
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Team
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomStatus
import com.coinche.domain.multiplayer.TokenRules
import com.coinche.protocol.DbPaths
import com.coinche.protocol.dto.ActionDto
import com.coinche.protocol.dto.PublicStateDto
import com.coinche.protocol.dto.RejectionDto
import com.coinche.protocol.dto.SeatDto
import com.coinche.protocol.mapper.GameStateMapper
import com.coinche.protocol.mapper.ProtocolException
import com.coinche.protocol.mapper.RoomMapper
import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

/**
 * Cerveau de l'arbitre : logique PURE (aucun accès réseau), donc testable sur PC.
 * À partir d'un [RoomSnapshot], décide des écritures à faire. Il réutilise tel quel le moteur du jeu
 * (`GameReducer`) et l'IA (`CoincheBot`, qui ne voit que `viewFor(siège)`).
 *
 * Sécurité : tout ce qui vient d'un client (intention) est revérifié ici — propriété du siège, version
 * de l'état, légalité du coup par le moteur. Les règles RTDB ne sont qu'une première barrière.
 */
class RefereeCore(
    private val random: Random = SecureRandom().asKotlinRandom(),
    private val botLevel: BotLevel = BotLevel.NORMAL,
    private val timing: RefereeTiming = RefereeTiming(),
) {
    private val bot = CoincheBot(botLevel, random)

    // ======================================================================================== Intentions

    /** Traite une intention client ; elle est toujours supprimée de la file, acceptée ou non. */
    fun handleAction(snap: RoomSnapshot, key: String, action: ActionDto, now: Long): RefereeOutcome {
        val consumed = mapOf<String, Any?>(DbPaths.action(snap.code, key) to null)
        return if (action.type == ActionDto.START) start(snap, action, now, consumed) else play(snap, action, now, consumed)
    }

    private fun start(snap: RoomSnapshot, action: ActionDto, now: Long, consumed: Map<String, Any?>): RefereeOutcome {
        val meta = snap.meta ?: return dropped(consumed, "salon introuvable")
        if (meta.status != RoomStatus.LOBBY.name) return dropped(consumed, "partie déjà lancée")
        if (action.uid != meta.hostUid) return dropped(consumed, "lancement refusé : pas l'hôte")

        val humans = snap.seats.filterValues { it.uid != null }
        val fill = action.fillWithBots ?: true
        if (humans.isEmpty() || (!fill && humans.size < Seat.entries.size)) {
            return dropped(consumed, "pas assez de joueurs assis")
        }

        val uids = humans.values.mapNotNull { it.uid }.distinct()
        if (uids.any { (snap.tokens[it] ?: TokenRules.INITIAL) < TokenRules.STAKE }) {
            return dropped(consumed, "jetons insuffisants")
        }

        // Sièges définitifs : humains assis + bots sur les places vides.
        val botNames = BotNames.pick(Seat.entries.size, taken = humans.values.map { it.name }).iterator()
        val seats = Seat.entries.associate { seat ->
            seat.name to (
                snap.seats[seat.name]?.takeIf { it.uid != null }?.copy(botControlled = false, connected = true)
                    ?: SeatDto(uid = null, name = botNames.next(), botControlled = true, connected = true)
                )
        }
        val players = Seat.entries.associateWith { seat ->
            val s = seats.getValue(seat.name)
            Player(seat, s.name, if (s.botControlled) PlayerType.BOT else PlayerType.HUMAN)
        }
        val initial = GameState(players = players, rules = RoomMapper.rules(meta.rules))
        val dealt = reduce(initial, GameAction.StartRound(Dealer(random).newDeck()))
            ?: return dropped(consumed, "distribution impossible")

        val updates = consumed +
            mapOf<String, Any?>(
                DbPaths.meta(snap.code) + "/status" to RoomStatus.PLAYING.name,
                DbPaths.meta(snap.code) + "/pot" to TokenRules.POT,
            ) +
            uids.associate { tokenUpdate(snap, it, -TokenRules.STAKE) } +
            seats.mapKeys { (name, _) -> DbPaths.seats(snap.code) + "/$name" } +
            stateUpdates(snap, dealt.state, dealt.events, version = 1, now = now, previous = null)
        return RefereeOutcome(updates, summary = "partie lancée (${humans.size} humain(s))")
    }

    private fun play(snap: RoomSnapshot, action: ActionDto, now: Long, consumed: Map<String, Any?>): RefereeOutcome {
        val seat = runCatching { GameStateMapper.seat(action.seat) }.getOrNull()
            ?: return dropped(consumed, "siège invalide")
        val reject = { reason: String -> rejected(snap, seat, reason, now, consumed) }

        val meta = snap.meta ?: return reject("Salon introuvable")
        if (meta.status != RoomStatus.PLAYING.name) return reject("La partie n'est pas en cours")
        val public = snap.public ?: return reject("La partie n'est pas en cours")
        val seatDto = snap.seats[seat.name]
        if (seatDto?.uid == null || seatDto.uid != action.uid) return reject("Ce siège n'est pas le vôtre")
        if (action.stateVersion != public.stateVersion) return reject("La partie a avancé entre-temps")

        val gameAction = try {
            RoomMapper.toGameAction(action)
        } catch (e: ProtocolException) {
            return reject(e.message ?: "Action illisible")
        } ?: return reject("Action inattendue")

        val state = GameStateMapper.fromServer(public, snap.seats, snap.hands)
        return when (val r = GameReducer.reduce(state, gameAction)) {
            is ReduceResult.Invalid -> reject(r.reason)
            is ReduceResult.Success -> {
                val updates = consumed +
                    // Le joueur agit : s'il était remplacé par un bot (déconnexion), il reprend sa place.
                    (if (seatDto.botControlled) seatBack(snap.code, seat) else emptyMap()) +
                    mapOf(DbPaths.rejection(snap.code, seat) to null) +
                    stateUpdates(snap, r.state, r.events, public.stateVersion + 1, now, public)
                RefereeOutcome(updates, summary = "${seat.label} : ${describe(gameAction)}")
            }
        }
    }

    // ======================================================================================== Automatismes

    /**
     * Prochaine étape que l'arbitre doit jouer lui-même, ou null s'il faut attendre un humain :
     * coup d'un bot (ou d'un joueur inactif), ramassage du pli, redistribution, donne suivante.
     */
    fun nextAutomaticStep(snap: RoomSnapshot, now: Long): RefereeOutcome? {
        val meta = snap.meta ?: return null
        if (meta.status != RoomStatus.PLAYING.name) return null
        val public = snap.public ?: return null
        val state = GameStateMapper.fromServer(public, snap.seats, snap.hands)
        val since = public.updatedAt

        val (action, notBefore) = when (val phase = state.phase) {
            GamePhase.Bidding, GamePhase.Playing -> {
                val seat = state.currentSeat
                val seatDto = snap.seats[seat.name]
                val inactive = now - public.turnStartedAt >= timing.turnTimeoutMs
                if (seatDto?.botControlled != true && !inactive) return null // on attend ce joueur
                val view = state.viewFor(seat)
                val freshDeal = phase == GamePhase.Bidding && state.bidding?.bids.isNullOrEmpty()
                val delay = timing.botMoveMs + if (freshDeal) timing.dealAnimationMs else 0
                val a = if (phase == GamePhase.Bidding) GameAction.PlaceBid(seat, bot.chooseBid(view))
                else GameAction.PlayCard(seat, bot.chooseCard(view))
                a to if (inactive && seatDto?.botControlled != true) now else since + delay
            }
            is GamePhase.TrickCompleted -> GameAction.CollectTrick to since + timing.trickDisplayMs
            GamePhase.Redeal -> GameAction.StartRound(Dealer(random).newDeck()) to since + timing.redealMs
            is GamePhase.RoundOver -> GameAction.StartRound(Dealer(random).newDeck()) to since + timing.nextRoundMs
            GamePhase.NotStarted, is GamePhase.GameOver -> return null
        }

        if (notBefore > now) return RefereeOutcome(emptyMap(), notBefore, "attente")
        val r = reduce(state, action) ?: return null
        val updates = stateUpdates(snap, r.state, r.events, public.stateVersion + 1, now, public)
        return RefereeOutcome(updates, summary = "auto : ${describe(action)}")
    }

    // ======================================================================================== Présence

    /**
     * Un joueur assis change de connexion pendant la partie : hors ligne → un bot prend sa place
     * (son uid reste réservé : il relit toujours sa main) ; de retour → il reprend la main.
     */
    fun handlePresence(snap: RoomSnapshot, uid: String, online: Boolean): RefereeOutcome? {
        if (snap.meta?.status != RoomStatus.PLAYING.name) return null
        val (seatName, seatDto) = snap.seats.entries.firstOrNull { it.value.uid == uid } ?: return null
        val seat = GameStateMapper.seat(seatName)
        return when {
            online && seatDto.botControlled -> RefereeOutcome(seatBack(snap.code, seat), summary = "${seat.label} de retour")
            !online && !seatDto.botControlled -> RefereeOutcome(
                mapOf(
                    DbPaths.seat(snap.code, seat) + "/botControlled" to true,
                    DbPaths.seat(snap.code, seat) + "/connected" to false,
                ),
                summary = "${seat.label} déconnecté : un bot prend le relais",
            )
            else -> null
        }
    }

    // ======================================================================================== Écritures

    /** Nouvel état : nœud public (version +1), les 4 mains privées, statut du salon en fin de partie. */
    private fun stateUpdates(
        snap: RoomSnapshot,
        state: GameState,
        events: List<GameEvent>,
        version: Long,
        now: Long,
        previous: PublicStateDto?,
    ): Map<String, Any?> {
        val code = snap.code
        val public = GameStateMapper.toPublic(state, version, updatedAt = now, events = events)
        val turnChanged = previous == null || previous.currentSeat != public.currentSeat || previous.phase != public.phase
        public.turnStartedAt = if (turnChanged) now else previous!!.turnStartedAt

        val hands = GameStateMapper.toHands(state).mapKeys { (seat, _) -> DbPaths.hands(code) + "/$seat" }
        val phase = state.phase
        val status: Map<String, Any?> = if (phase is GamePhase.GameOver) {
            // Gains écrits avec le statut FINISHED, dans la même mise à jour atomique : versés une seule fois.
            mapOf<String, Any?>(DbPaths.meta(code) + "/status" to RoomStatus.FINISHED.name) + payouts(snap, phase.winner)
        } else {
            emptyMap()
        }
        return mapOf(DbPaths.public(code) to public) + hands + status
    }

    private fun payouts(snap: RoomSnapshot, winner: Team): Map<String, Any?> {
        val pot = snap.meta?.pot ?: 0
        if (pot <= 0) return emptyMap()
        val humans = snap.seats.filterValues { it.uid != null }.mapKeys { (name, _) -> Seat.valueOf(name) }
        return TokenRules.payouts(humans.keys, winner, pot).entries.associate { (seat, gain) ->
            tokenUpdate(snap, humans.getValue(seat).uid!!, gain)
        }
    }

    /** Nouveau solde, calculé sur l'instantané lu juste avant, écrit avec le reste (atomique). */
    private fun tokenUpdate(snap: RoomSnapshot, uid: String, delta: Int): Pair<String, Any?> =
        DbPaths.tokens(uid) to (snap.tokens[uid] ?: TokenRules.INITIAL) + delta

    private fun seatBack(code: RoomCode, seat: Seat) = mapOf<String, Any?>(
        DbPaths.seat(code, seat) + "/botControlled" to false,
        DbPaths.seat(code, seat) + "/connected" to true,
    )

    private fun rejected(snap: RoomSnapshot, seat: Seat, reason: String, now: Long, consumed: Map<String, Any?>) =
        RefereeOutcome(
            consumed + (DbPaths.rejection(snap.code, seat) to RejectionDto(reason, snap.public?.stateVersion ?: 0, now)),
            summary = "refus ${seat.label} : $reason",
        )

    private fun dropped(consumed: Map<String, Any?>, reason: String) = RefereeOutcome(consumed, summary = "ignorée : $reason")

    private fun reduce(state: GameState, action: GameAction): ReduceResult.Success? =
        GameReducer.reduce(state, action) as? ReduceResult.Success

    private fun describe(action: GameAction): String = when (action) {
        is GameAction.PlaceBid -> action.action.label
        is GameAction.PlayCard -> action.card.toString()
        is GameAction.DeclareAnnouncements -> "annonce"
        is GameAction.StartRound -> "distribution"
        GameAction.CollectTrick -> "ramassage du pli"
    }
}
