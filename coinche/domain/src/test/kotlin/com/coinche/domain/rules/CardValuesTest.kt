package com.coinche.domain.rules

import com.coinche.domain.model.Card
import com.coinche.domain.model.PlayedCard
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Trick
import com.coinche.domain.model.TrumpMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardValuesTest {

    private fun c(rank: Rank, suit: Suit) = Card(suit, rank)

    @Test
    fun `chaque mode totalise 162 points avec le dix de der`() {
        TrumpMode.ALL.forEach { mode ->
            val total = CardValues.sumPoints(Card.FULL_DECK, mode) + CardValues.DIX_DE_DER
            assertEquals(162, total, "Total incorrect pour ${mode.label}")
        }
    }

    @Test
    fun `valet et neuf d'atout dominent l'as`() {
        val mode = TrumpMode.Trump(Suit.HEARTS)
        val order = listOf(Rank.JACK, Rank.NINE, Rank.ACE, Rank.TEN, Rank.KING, Rank.QUEEN, Rank.EIGHT, Rank.SEVEN)
        val strengths = order.map { c(it, Suit.HEARTS).rankStrength(mode) }
        assertEquals(strengths.sortedDescending(), strengths)
    }

    @Test
    fun `hors atout le valet bat le neuf`() {
        val mode = TrumpMode.Trump(Suit.HEARTS)
        assertTrue(CardValues.beats(c(Rank.JACK, Suit.SPADES), c(Rank.NINE, Suit.SPADES), mode, Suit.SPADES))
    }

    @Test
    fun `le plus petit atout coupe l'as de la couleur demandee`() {
        val mode = TrumpMode.Trump(Suit.CLUBS)
        val trick = Trick(Seat.SOUTH)
            .play(Seat.SOUTH, c(Rank.ACE, Suit.SPADES))
            .play(Seat.WEST, c(Rank.SEVEN, Suit.CLUBS))
            .play(Seat.NORTH, c(Rank.TEN, Suit.SPADES))
            .play(Seat.EAST, c(Rank.ACE, Suit.HEARTS))
        assertEquals(Seat.WEST, trick.currentWinner(mode)?.seat)
        assertEquals(11 + 0 + 10 + 11, trick.points(mode))
    }

    @Test
    fun `en tout atout on ne coupe pas et le neuf bat l'as`() {
        val plays = listOf(
            PlayedCard(Seat.SOUTH, c(Rank.ACE, Suit.DIAMONDS)),
            PlayedCard(Seat.EAST, c(Rank.JACK, Suit.SPADES)), // valet d'une autre couleur : défausse
            PlayedCard(Seat.NORTH, c(Rank.NINE, Suit.DIAMONDS)),
            PlayedCard(Seat.WEST, c(Rank.KING, Suit.DIAMONDS)),
        )
        assertEquals(Seat.NORTH, CardValues.winningPlay(plays, TrumpMode.AllTrump)?.seat)
        assertFalse(c(Rank.JACK, Suit.SPADES).isTrump(TrumpMode.AllTrump))
    }

    @Test
    fun `en sans atout l'as vaut 19 et seul la couleur demandee gagne`() {
        assertEquals(19, c(Rank.ACE, Suit.CLUBS).points(TrumpMode.NoTrump))
        val plays = listOf(
            PlayedCard(Seat.SOUTH, c(Rank.SEVEN, Suit.HEARTS)),
            PlayedCard(Seat.EAST, c(Rank.ACE, Suit.SPADES)),
            PlayedCard(Seat.NORTH, c(Rank.EIGHT, Suit.HEARTS)),
            PlayedCard(Seat.WEST, c(Rank.JACK, Suit.CLUBS)),
        )
        assertEquals(Seat.NORTH, CardValues.winningPlay(plays, TrumpMode.NoTrump)?.seat)
    }

    @Test
    fun `l'ordre de jeu est anti-horaire et les partenaires sont en face`() {
        assertEquals(listOf(Seat.WEST, Seat.NORTH, Seat.EAST, Seat.SOUTH), (1..4).map { Seat.SOUTH.next(it) })
        assertEquals(Seat.NORTH, Seat.SOUTH.partner)
        assertEquals(Seat.WEST, Seat.EAST.partner)
    }
}
