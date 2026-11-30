package com.coinche.domain.rules

import com.coinche.domain.model.Bid
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.BiddingState
import com.coinche.domain.model.CoincheLevel
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BiddingRulesTest {

    private val take80 = BidAction.Take(ContractLevel.L80, TrumpMode.Trump(Suit.HEARTS))

    private fun bidding(vararg actions: BidAction): BiddingState =
        actions.foldIndexed(BiddingState(Seat.SOUTH)) { i, b, a -> b.with(Bid(Seat.SOUTH.next(i), a)) }

    @Test
    fun `prise puis trois passes termine les encheres`() {
        val outcome = BiddingRules.outcome(bidding(take80, BidAction.Pass, BidAction.Pass, BidAction.Pass))
        val done = assertIs<BiddingRules.Outcome.Done>(outcome)
        assertEquals(Seat.SOUTH, done.contract.taker)
        assertEquals(ContractLevel.L80, done.contract.level)
    }

    @Test
    fun `quatre passes - redistribution`() {
        val b = bidding(BidAction.Pass, BidAction.Pass, BidAction.Pass, BidAction.Pass)
        assertEquals(BiddingRules.Outcome.AllPassed, BiddingRules.outcome(b))
    }

    @Test
    fun `trois passes avant toute prise ne terminent pas`() {
        assertEquals(BiddingRules.Outcome.Ongoing, BiddingRules.outcome(bidding(BidAction.Pass, BidAction.Pass, BidAction.Pass)))
    }

    @Test
    fun `il faut surencherir strictement`() {
        val b = bidding(BidAction.Take(ContractLevel.L90, TrumpMode.NoTrump))
        assertFalse(BiddingRules.isLegal(take80, Seat.EAST, b))
        assertTrue(BiddingRules.isLegal(BidAction.Take(ContractLevel.L100, TrumpMode.AllTrump), Seat.EAST, b))
    }

    @Test
    fun `seuls les adversaires coinchent, seuls les preneurs surcoinchent`() {
        val afterTake = bidding(take80) // Sud a pris
        assertTrue(BiddingRules.options(afterTake, Seat.EAST).canCoinche)
        assertFalse(BiddingRules.options(afterTake, Seat.NORTH).canCoinche)

        val afterCoinche = bidding(take80, BidAction.Coinche) // Est coinche, Nord parle
        assertEquals(CoincheLevel.COINCHED, afterCoinche.coincheLevel)
        assertTrue(BiddingRules.options(afterCoinche, Seat.NORTH).canSurcoinche)
        assertFalse(BiddingRules.options(afterCoinche, Seat.WEST).canSurcoinche)
        assertFalse(BiddingRules.options(afterCoinche, Seat.NORTH).canTake) // surenchère bloquée par défaut
    }

    @Test
    fun `la surcoinche termine immediatement`() {
        val outcome = BiddingRules.outcome(bidding(take80, BidAction.Coinche, BidAction.Surcoinche))
        val done = assertIs<BiddingRules.Outcome.Done>(outcome)
        assertEquals(CoincheLevel.SURCOINCHED, done.contract.coincheLevel)
        assertEquals(4, done.contract.multiplier)
    }

    @Test
    fun `capot et generale au-dessus de 180`() {
        val b = bidding(BidAction.Take(ContractLevel.L180, TrumpMode.AllTrump))
        assertEquals(listOf(ContractLevel.CAPOT, ContractLevel.GENERALE), BiddingRules.options(b, Seat.EAST).availableLevels)
    }
}
