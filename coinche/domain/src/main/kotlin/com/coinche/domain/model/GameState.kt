package com.coinche.domain.model

import com.coinche.domain.rules.GameRules
import kotlinx.serialization.Serializable

/**
 * Phases de la machine à états. Transitions (voir GameReducer) :
 *
 *   NotStarted ─StartRound─▶ Bidding ─(4 passes)─▶ Redeal ─StartRound─▶ Bidding
 *                              │
 *                              └─(contrat)─▶ Playing ⇄ TrickCompleted ─CollectTrick (8e pli)─▶ RoundOver | GameOver
 *                                                                                                  │
 *                                                                          RoundOver ─StartRound─▶ Bidding
 */
@Serializable
sealed interface GamePhase {
    @Serializable
    data object NotStarted : GamePhase

    @Serializable
    data object Bidding : GamePhase

    /** Tout le monde a passé : on redistribue (le donneur tourne). */
    @Serializable
    data object Redeal : GamePhase

    @Serializable
    data object Playing : GamePhase

    /** Pli complet affiché, en attente de l'animation de ramassage (action CollectTrick). */
    @Serializable
    data class TrickCompleted(val winner: Seat) : GamePhase

    @Serializable
    data class RoundOver(val result: RoundResult) : GamePhase

    @Serializable
    data class GameOver(val winner: Team, val lastResult: RoundResult) : GamePhase
}

/**
 * Historique des enchères d'une donne et lectures dérivées.
 * La validation des enchères est dans [com.coinche.domain.rules.BiddingRules].
 */
@Serializable
data class BiddingState(
    val opener: Seat,
    val bids: List<Bid> = emptyList(),
) {
    /** Dernière prise (le contrat le plus haut annoncé). */
    val highestTake: Bid?
        get() = bids.lastOrNull { it.action is BidAction.Take }

    val highestLevel: ContractLevel?
        get() = (highestTake?.action as? BidAction.Take)?.level

    /** Niveau de coinche appliqué à la DERNIÈRE prise (une surenchère efface la coinche). */
    val coincheLevel: CoincheLevel
        get() {
            val lastTakeIndex = bids.indexOfLast { it.action is BidAction.Take }
            if (lastTakeIndex < 0) return CoincheLevel.NONE
            val after = bids.drop(lastTakeIndex + 1).map { it.action }
            return when {
                BidAction.Surcoinche in after -> CoincheLevel.SURCOINCHED
                BidAction.Coinche in after -> CoincheLevel.COINCHED
                else -> CoincheLevel.NONE
            }
        }

    /** Contrat tel qu'il résulterait si les enchères s'arrêtaient maintenant. */
    val currentContract: Contract?
        get() {
            val take = highestTake ?: return null
            val action = take.action as BidAction.Take
            return Contract(take.seat, action.level, action.trumpMode, coincheLevel)
        }

    val consecutivePasses: Int
        get() = bids.takeLastWhile { it.action is BidAction.Pass }.size

    /** Les 4 joueurs ont passé sans aucune prise : redistribution. */
    val allPassed: Boolean
        get() = bids.size >= Seat.entries.size && bids.all { it.action is BidAction.Pass }

    /** Prochain joueur à parler. */
    val nextSeat: Seat
        get() = bids.lastOrNull()?.seat?.next() ?: opener

    fun with(bid: Bid): BiddingState = copy(bids = bids + bid)
}

/**
 * État complet et immuable d'une partie. C'est l'unique source de vérité,
 * exposée à l'UI via un StateFlow<GameState>. Sérialisable : la partie en cours est sauvegardée
 * à chaque changement et restaurée au redémarrage (les bots n'ont aucun état propre).
 */
@Serializable
data class GameState(
    val phase: GamePhase = GamePhase.NotStarted,
    val players: Map<Seat, Player>,
    val rules: GameRules = GameRules(),
    /** Premier donneur : Est, pour que Sud (le joueur) parle et entame en premier. */
    val dealer: Seat = Seat.EAST,
    /** Joueur dont on attend l'action (enchère ou carte), ou gagnant du pli en TrickCompleted. */
    val currentSeat: Seat = dealer.next(),
    val bidding: BiddingState? = null,
    val contract: Contract? = null,
    val currentTrick: Trick? = null,
    val completedTricks: List<CompletedTrick> = emptyList(),
    /** Toutes les annonces détectées pour la donne (Belote comprise). */
    val announcements: List<Announcement> = emptyList(),
    val roundNumber: Int = 0,
    /** Score cumulé de la partie. */
    val scores: TeamScores = TeamScores.ZERO,
    val history: List<RoundResult> = emptyList(),
) {
    init {
        require(players.keys == Seat.entries.toSet()) { "Il faut exactement un joueur par place" }
        require(players.all { (seat, player) -> seat == player.seat }) { "Incohérence place/joueur" }
    }

    fun player(seat: Seat): Player = players.getValue(seat)

    fun hand(seat: Seat): List<Card> = player(seat).hand

    val currentPlayer: Player get() = player(currentSeat)

    val isHumanTurn: Boolean get() = currentPlayer.isHuman

    val humanSeat: Seat? get() = players.values.firstOrNull { it.isHuman }?.seat

    val trumpMode: TrumpMode? get() = contract?.trumpMode

    /** Toutes les cartes déjà jouées dans la donne (mémoire des bots). */
    val playedCards: List<Card>
        get() = completedTricks.flatMap { it.trick.cards } + (currentTrick?.cards ?: emptyList())

    fun tricksWonBy(team: Team): List<CompletedTrick> =
        completedTricks.filter { it.winner.team == team }

    fun cardPointsOf(team: Team): Int = tricksWonBy(team).sumOf { it.points }

    /** Annonces (hors Belote) que [seat] peut encore déclarer : premier pli, avant d'avoir posé sa carte. */
    fun pendingAnnouncements(seat: Seat): List<Announcement> {
        if (phase != GamePhase.Playing || completedTricks.isNotEmpty()) return emptyList()
        if (currentTrick?.plays.orEmpty().any { it.seat == seat }) return emptyList()
        return announcements.filter { it.seat == seat && !it.type.isBelote && !it.declared }
    }

    fun updatePlayer(seat: Seat, transform: (Player) -> Player): GameState =
        copy(players = players + (seat to transform(player(seat))))

    companion object {
        const val TRICKS_PER_ROUND = 8

        fun initial(
            humanName: String = "Vous",
            rules: GameRules = GameRules(),
            botNames: Map<Seat, String> = emptyMap(),
        ): GameState = GameState(
            players = mapOf(
                Seat.SOUTH to Player(Seat.SOUTH, humanName, PlayerType.HUMAN),
                Seat.EAST to Player(Seat.EAST, botNames[Seat.EAST] ?: "Est", PlayerType.BOT),
                Seat.NORTH to Player(Seat.NORTH, botNames[Seat.NORTH] ?: "Nord", PlayerType.BOT),
                Seat.WEST to Player(Seat.WEST, botNames[Seat.WEST] ?: "Ouest", PlayerType.BOT),
            ),
            rules = rules,
        )
    }
}
