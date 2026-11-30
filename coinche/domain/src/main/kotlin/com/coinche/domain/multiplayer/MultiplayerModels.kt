package com.coinche.domain.multiplayer

import com.coinche.domain.engine.GameEvent
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.rules.GameRules
import kotlin.random.Random

/** Identifiant stable d'un joueur (uid Firebase Anonymous Auth, mais le domaine l'ignore). */
@JvmInline
value class PlayerId(val value: String)

/**
 * Code de salon à 6 caractères, ex. « COIN42 ».
 * Les codes générés évitent les caractères ambigus (0/O, 1/I/L) ; un code saisi est accepté s'il est en [A-Z0-9].
 */
@JvmInline
value class RoomCode(val value: String) {
    init {
        require(PATTERN.matches(value)) { "Code de salon invalide : « $value » (6 lettres ou chiffres)" }
    }

    override fun toString(): String = value

    companion object {
        const val LENGTH = 6
        private val PATTERN = Regex("^[A-Z0-9]{$LENGTH}$")
        private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

        /** Saisie utilisateur → code normalisé (majuscules, sans espaces), ou null si invalide. */
        fun parse(input: String): RoomCode? =
            input.trim().uppercase().replace(" ", "").takeIf { PATTERN.matches(it) }?.let(::RoomCode)

        fun random(random: Random = Random.Default): RoomCode =
            RoomCode(String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] }))
    }
}

enum class RoomStatus { LOBBY, PLAYING, FINISHED, ABANDONED }

/** Occupant d'un siège. Un humain déconnecté garde son [playerId] (réservé) mais passe en [isBot]. */
data class SeatOccupant(
    val playerId: PlayerId?,
    val name: String,
    val isBot: Boolean,
    val connected: Boolean,
) {
    val isHuman: Boolean get() = playerId != null
}

data class RoomMember(
    val playerId: PlayerId,
    val name: String,
    val online: Boolean,
)

/** Salon : métadonnées, membres et composition de la table. */
data class Room(
    val code: RoomCode,
    val hostId: PlayerId,
    val status: RoomStatus,
    val rules: GameRules,
    val seats: Map<Seat, SeatOccupant>,
    val members: List<RoomMember>,
) {
    fun seatOf(player: PlayerId): Seat? = seats.entries.firstOrNull { it.value.playerId == player }?.key

    fun isFree(seat: Seat): Boolean = seats[seat]?.playerId == null

    val humanCount: Int get() = seats.values.count { it.isHuman }

    /** L'hôte peut lancer dès qu'il est assis ; les sièges vides seront tenus par des bots si demandé. */
    fun canStart(by: PlayerId, fillWithBots: Boolean): Boolean =
        status == RoomStatus.LOBBY && by == hostId && seatOf(by) != null &&
            (fillWithBots || seats.size == Seat.entries.size && seats.values.all { it.isHuman })
}

/** Ce que l'écran en ligne observe, émis à chaque changement côté serveur. */
sealed interface RoomState {
    data object Connecting : RoomState

    /** Salle d'attente : choix des places, attente de l'hôte. */
    data class Lobby(val room: Room, val me: PlayerId) : RoomState {
        val mySeat: Seat? get() = room.seatOf(me)
        val isHost: Boolean get() = room.hostId == me
    }

    /**
     * Partie en cours. [game] est la vue MASQUÉE de [mySeat] : sa main réelle, des cartes masquées pour les
     * autres (voir `GameStateMapper.fromClient`). Elle sert à l'affichage, jamais au `GameReducer`.
     * [mySeat] est null pour un spectateur.
     */
    data class InGame(
        val room: Room,
        val me: PlayerId,
        val mySeat: Seat?,
        val game: GameState,
        val stateVersion: Long,
        val lastEvents: List<GameEvent>,
        /** Dernier refus de l'arbitre pour MON siège sur cet état (ex. « Carte non autorisée »), sinon null. */
        val rejection: String? = null,
    ) : RoomState {
        /** Les actions de jeu ne sont possibles que pour le siège dont c'est le tour. */
        val isMyTurn: Boolean get() = mySeat != null && game.currentSeat == mySeat
    }

    data class Finished(val room: Room, val game: GameState) : RoomState

    /** Salon fermé, introuvable ou quitté : l'écran revient au menu. */
    data class Closed(val reason: MultiplayerError) : RoomState
}

/** Erreurs métier du mode en ligne, transportées dans `Result.failure`. */
sealed class MultiplayerError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class NotSignedIn : MultiplayerError("Connexion au service de jeu impossible")
    class RoomNotFound(val code: RoomCode) : MultiplayerError("Aucun salon avec le code $code")
    class RoomCodeCollision : MultiplayerError("Impossible de générer un code de salon libre")
    class GameAlreadyStarted(val code: RoomCode) : MultiplayerError("La partie $code a déjà commencé")
    class SeatTaken(val seat: Seat) : MultiplayerError("La place ${seat.label} est déjà prise")
    class NotSeated : MultiplayerError("Choisissez d'abord une place à la table")
    class NotHost : MultiplayerError("Seul l'hôte peut lancer la partie")
    class NotYourTurn : MultiplayerError("Ce n'est pas votre tour")
    class StaleState : MultiplayerError("La partie a avancé entre-temps : action ignorée")
    class Rejected(reason: String) : MultiplayerError(reason)
    class Network(cause: Throwable) : MultiplayerError("Problème de connexion : ${cause.message}", cause)
}
