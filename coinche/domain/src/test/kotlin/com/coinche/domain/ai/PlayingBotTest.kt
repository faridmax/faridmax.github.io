package com.coinche.domain.ai

import com.coinche.domain.card
import com.coinche.domain.cards
import com.coinche.domain.model.CompletedTrick
import com.coinche.domain.model.Contract
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Trick
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.trickOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayingBotTest {

    private val hearts = TrumpMode.Trump(Suit.HEARTS)
    private val southTakes = Contract(Seat.SOUTH, ContractLevel.L100, hearts)
    private val eastTakes = Contract(Seat.EAST, ContractLevel.L100, hearts)

    @Test
    fun `dernier a jouer - prend avec le 10 et garde l'as`() {
        // Ordre de jeu : Ouest → Nord → Est → Sud.
        val view = playView(Seat.SOUTH, cards("A♠", "10♠", "7♦"), southTakes, trickOf(Seat.WEST, "R♠", "7♠", "8♠"))
        assertEquals(card("10♠"), PlayingBot.choose(view))
    }

    @Test
    fun `partenaire maitre - charge le pli`() {
        // Ordre de jeu : Ouest → Nord → Est → Sud. Nord (partenaire) est maître avec l'As.
        val view = playView(Seat.SOUTH, cards("10♣", "R♣", "7♦"), southTakes, trickOf(Seat.WEST, "7♣", "A♣", "8♣"))
        assertEquals(card("10♣"), PlayingBot.choose(view))
    }

    @Test
    fun `preneur - fait tomber les atouts avec le valet`() {
        val hand = cards("V♥", "7♥", "8♥", "A♠", "7♦", "8♦", "9♣", "10♣")
        assertEquals(card("V♥"), PlayingBot.choose(playView(Seat.SOUTH, hand, southTakes, Trick(Seat.SOUTH))))
    }

    @Test
    fun `defense - se defausse de la plus petite carte`() {
        // Est (adversaire) entame l'As, Sud joue juste après.
        val view = playView(Seat.SOUTH, cards("7♦", "10♦", "R♣"), eastTakes, trickOf(Seat.EAST, "A♠"))
        assertEquals(card("7♦"), PlayingBot.choose(view))
    }

    @Test
    fun `memoire - coupes et absence d'atout deduites`() {
        // Ordre de jeu : Sud → Ouest → Nord → Est.
        // Pli 1 : Ouest entame A♠, Nord 7♠, Est défausse 8♦ alors que son partenaire Ouest est maître → libre.
        // Pli 2 : Nord entame A♣, Est défausse 9♦ alors que Nord (adversaire) est maître → Est n'a plus d'atout.
        val t1 = trickOf(Seat.WEST, "A♠", "7♠", "8♦", "9♠")
        val t2 = trickOf(Seat.NORTH, "A♣", "9♦", "7♣", "8♣")
        val completed = listOf(
            CompletedTrick(t1, Seat.WEST, 11, isLast = false),
            CompletedTrick(t2, Seat.NORTH, 11, isLast = false),
        )
        val view = playView(Seat.SOUTH, cards("V♥", "A♦"), southTakes, Trick(Seat.SOUTH), completed)
        val memory = CardMemory.from(view)
        assertTrue(memory.isVoid(Seat.EAST, Suit.SPADES))
        assertTrue(memory.isVoid(Seat.EAST, Suit.CLUBS))
        assertTrue(memory.isVoid(Seat.EAST, Suit.HEARTS))
        assertFalse(memory.isVoid(Seat.WEST, Suit.HEARTS))
    }
}
