package com.coinche.domain.ai

import com.coinche.domain.cards
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HandEvaluatorTest {

    @Test
    fun `valet neuf as d'atout plus un as exterieur - au moins 100 a coeur`() {
        val best = assertNotNull(HandEvaluator.best(cards("V♥", "9♥", "A♥", "7♥", "A♠", "7♠", "8♦", "9♣")))
        assertEquals(TrumpMode.Trump(Suit.HEARTS), best.trumpMode)
        assertTrue(best.estimatedContract >= 100)
    }

    @Test
    fun `main faible - aucune prise`() {
        assertNull(HandEvaluator.best(cards("7♠", "8♠", "9♦", "10♦", "D♣", "8♣", "7♥", "R♥")))
    }

    @Test
    fun `quatre as - sans atout`() {
        val best = assertNotNull(HandEvaluator.best(cards("A♠", "10♠", "A♥", "A♦", "A♣", "7♠", "8♥", "9♦")))
        assertEquals(TrumpMode.NoTrump, best.trumpMode)
    }

    @Test
    fun `trois valets et deux neuf - tout atout`() {
        val best = assertNotNull(HandEvaluator.best(cards("V♠", "9♠", "V♥", "9♥", "V♦", "7♣", "8♣", "7♦")))
        assertEquals(TrumpMode.AllTrump, best.trumpMode)
    }
}
