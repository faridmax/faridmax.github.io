package com.coinche.app.presentation.game

import com.coinche.domain.engine.viewFor
import com.coinche.domain.model.Announcement
import com.coinche.domain.model.Bid
import com.coinche.domain.model.Card
import com.coinche.domain.model.Contract
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.PlayedCard
import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Team
import com.coinche.domain.model.TeamScores
import com.coinche.domain.rules.AnnouncementDetector
import com.coinche.domain.rules.BidOptions
import com.coinche.domain.rules.CardValues

/** Après le premier pli : seule l'équipe à la meilleure annonce déclarée marque ses annonces. */
private fun GameState.announcementPointsAfterFirstTrick(): TeamScores? {
    val mode = contract?.trumpMode ?: return null
    if (completedTricks.isEmpty()) return null
    val declared = announcements.filter { it.declared && !it.type.isBelote }
    if (declared.isEmpty()) return null
    val best = AnnouncementDetector.winningTeam(declared, mode, dealer.next()) ?: return null
    return TeamScores.ZERO.add(best, declared.filter { it.team == best }.sumOf { it.points })
}

data class SeatUi(
    val seat: Seat,
    val name: String,
    val cardCount: Int,
    val isDealer: Boolean,
    val isActive: Boolean,
    val isTaker: Boolean,
    /** Dernière enchère, affichée pendant la phase d'enchères. */
    val lastBid: String?,
)

data class HandCardUi(
    val card: Card,
    val playable: Boolean,
    /** Carte d'atout (contrat à la couleur) : elle brille. */
    val isTrump: Boolean = false,
)

data class BidPanelUi(
    val options: BidOptions,
    val highest: Bid?,
)

/** État d'écran, dérivé à 100 % de [GameState] (aucune logique métier dans l'UI). */
data class GameUiState(
    val phase: GamePhase = GamePhase.NotStarted,
    val roundNumber: Int = 0,
    val dealer: Seat = Seat.EAST,
    /** Donne tout juste distribuée (personne n'a encore parlé) : l'UI joue l'animation de distribution. */
    val isFreshDeal: Boolean = false,
    /** Couleur d'atout du contrat en cours (null en Sans Atout / Tout Atout ou avant le contrat). */
    val trumpSuit: Suit? = null,
    val seats: Map<Seat, SeatUi> = emptyMap(),
    val hand: List<HandCardUi> = emptyList(),
    val isMyTurnToPlay: Boolean = false,
    val trick: List<PlayedCard> = emptyList(),
    val trickWinner: Seat? = null,
    /** Dernier pli ramassé (panneau « Dernier pli »). */
    val lastTrick: List<PlayedCard> = emptyList(),
    /** Points de cartes déjà gagnés dans la donne en cours. */
    val roundPoints: TeamScores = TeamScores.ZERO,
    /** Mes annonces que je peux encore déclarer (premier pli, avant de jouer ma carte). */
    val declarable: List<Announcement> = emptyList(),
    /** Points d'annonces de la donne, connus après la comparaison de fin de premier pli. */
    val announcementPoints: TeamScores? = null,
    val bidPanel: BidPanelUi? = null,
    val contract: Contract? = null,
    val tricksWon: TeamScores = TeamScores.ZERO,
    val scores: TeamScores = TeamScores.ZERO,
    val targetScore: Int = 2000,
    val roundResult: RoundResult? = null,
    val gameWinner: Team? = null,
)

fun GameState.toUiState(): GameUiState {
    val human = humanSeat ?: Seat.SOUTH
    val view = viewFor(human)
    val inBidding = phase == GamePhase.Bidding
    val lastBids = bidding?.bids.orEmpty().groupBy { it.seat }.mapValues { (_, bids) -> bids.last().action.label }
    val playable = view.legalCards.toSet()

    val trumpSuit = contract?.trumpSuit
    return GameUiState(
        phase = phase,
        roundNumber = roundNumber,
        dealer = dealer,
        isFreshDeal = inBidding && bidding?.bids.isNullOrEmpty(),
        trumpSuit = trumpSuit,
        seats = players.mapValues { (seat, player) ->
            SeatUi(
                seat = seat,
                name = player.name,
                cardCount = player.hand.size,
                isDealer = seat == dealer,
                isActive = seat == currentSeat && (inBidding || phase == GamePhase.Playing),
                isTaker = contract?.taker == seat,
                lastBid = if (inBidding) lastBids[seat] else null,
            )
        },
        hand = CardValues.sortForDisplay(view.hand, contract?.trumpMode).map { HandCardUi(it, it in playable, isTrump = it.suit == trumpSuit) },
        isMyTurnToPlay = view.isMyTurn && phase == GamePhase.Playing,
        trick = currentTrick?.plays.orEmpty(),
        trickWinner = (phase as? GamePhase.TrickCompleted)?.winner,
        lastTrick = completedTricks.lastOrNull()?.trick?.plays.orEmpty(),
        roundPoints = completedTricks.fold(TeamScores.ZERO) { acc, t -> acc.add(t.winner.team, t.points) },
        declarable = pendingAnnouncements(human),
        announcementPoints = announcementPointsAfterFirstTrick(),
        bidPanel = view.bidOptions?.let { BidPanelUi(it, bidding?.highestTake) },
        contract = contract,
        tricksWon = completedTricks.fold(TeamScores.ZERO) { acc, t -> acc.add(t.winner.team, 1) },
        scores = scores,
        targetScore = rules.targetScore,
        roundResult = when (val p = phase) {
            is GamePhase.RoundOver -> p.result
            is GamePhase.GameOver -> p.lastResult
            else -> null
        },
        gameWinner = (phase as? GamePhase.GameOver)?.winner,
    )
}
