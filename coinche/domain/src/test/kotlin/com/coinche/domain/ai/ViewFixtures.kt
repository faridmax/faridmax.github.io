package com.coinche.domain.ai

import com.coinche.domain.engine.PlayerView
import com.coinche.domain.model.Bid
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.BiddingState
import com.coinche.domain.model.Card
import com.coinche.domain.model.CompletedTrick
import com.coinche.domain.model.Contract
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.Seat
import com.coinche.domain.model.TeamScores
import com.coinche.domain.model.Trick
import com.coinche.domain.rules.BiddingRules
import com.coinche.domain.rules.GameRules
import com.coinche.domain.rules.PlayRules

/** Vue d'enchères : [bids] sont prononcées dans l'ordre à partir de [opener], puis c'est à [seat] de parler. */
fun biddingView(seat: Seat, hand: List<Card>, opener: Seat, vararg bids: BidAction): PlayerView {
    val bidding = bids.foldIndexed(BiddingState(opener)) { i, b, a -> b.with(Bid(opener.next(i), a)) }
    require(bidding.nextSeat == seat) { "Ce serait à ${bidding.nextSeat} de parler" }
    return PlayerView(
        seat = seat, phase = GamePhase.Bidding, hand = hand, isMyTurn = true,
        legalCards = emptyList(), bidOptions = BiddingRules.options(bidding, seat), bidding = bidding,
        contract = null, currentTrick = null, completedTricks = emptyList(), announcements = emptyList(),
        dealer = opener.next(-1), scores = TeamScores.ZERO, rules = GameRules(),
    )
}

/** Vue de jeu : c'est à [seat] de jouer dans [trick]. */
fun playView(
    seat: Seat,
    hand: List<Card>,
    contract: Contract,
    trick: Trick,
    completed: List<CompletedTrick> = emptyList(),
): PlayerView {
    require(trick.nextSeat == seat) { "Ce serait à ${trick.nextSeat} de jouer" }
    return PlayerView(
        seat = seat, phase = GamePhase.Playing, hand = hand, isMyTurn = true,
        legalCards = PlayRules.legalCards(hand, trick, contract.trumpMode), bidOptions = null, bidding = null,
        contract = contract, currentTrick = trick, completedTricks = completed, announcements = emptyList(),
        dealer = Seat.WEST, scores = TeamScores.ZERO, rules = GameRules(),
    )
}
