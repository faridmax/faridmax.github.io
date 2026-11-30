package com.coinche.domain.engine

import com.coinche.domain.model.Announcement
import com.coinche.domain.model.BiddingState
import com.coinche.domain.model.Card
import com.coinche.domain.model.CompletedTrick
import com.coinche.domain.model.Contract
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.model.TeamScores
import com.coinche.domain.model.Trick
import com.coinche.domain.rules.BidOptions
import com.coinche.domain.rules.BiddingRules
import com.coinche.domain.rules.GameRules
import com.coinche.domain.rules.PlayRules

/**
 * Ce qu'un joueur a le droit de savoir : sa main et les informations publiques.
 * Les bots ne reçoivent QUE cette vue (pas de triche possible) ; l'UI l'utilise pour le joueur humain.
 */
data class PlayerView(
    val seat: Seat,
    val phase: GamePhase,
    val hand: List<Card>,
    val isMyTurn: Boolean,
    /** Cartes jouables (vide si ce n'est pas mon tour de jouer). */
    val legalCards: List<Card>,
    /** Enchères possibles (null si ce n'est pas mon tour de parler). */
    val bidOptions: BidOptions?,
    val bidding: BiddingState?,
    val contract: Contract?,
    val currentTrick: Trick?,
    val completedTricks: List<CompletedTrick>,
    /** Annonces montrées par les autres (déclarées au 1er pli) + toutes les miennes. */
    val announcements: List<Announcement>,
    val dealer: Seat,
    val scores: TeamScores,
    val rules: GameRules,
) {
    val playedCards: List<Card>
        get() = completedTricks.flatMap { it.trick.cards } + (currentTrick?.cards ?: emptyList())
}

fun GameState.viewFor(seat: Seat): PlayerView {
    val isTurn = currentSeat == seat && (phase == GamePhase.Bidding || phase == GamePhase.Playing)
    val hand = hand(seat)
    val trick = currentTrick
    val mode = contract?.trumpMode
    return PlayerView(
        seat = seat,
        phase = phase,
        hand = hand,
        isMyTurn = isTurn,
        legalCards = if (isTurn && phase == GamePhase.Playing && trick != null && mode != null) {
            PlayRules.legalCards(hand, trick, mode, rules)
        } else {
            emptyList()
        },
        bidOptions = bidding?.takeIf { isTurn && phase == GamePhase.Bidding }?.let { BiddingRules.options(it, seat, rules) },
        bidding = bidding,
        contract = contract,
        currentTrick = trick,
        completedTricks = completedTricks,
        // Mes annonces (déclarées ou non) + celles que les autres ont montrées.
        announcements = announcements.filter { it.seat == seat || (it.declared && !it.type.isBelote) },
        dealer = dealer,
        scores = scores,
        rules = rules,
    )
}
