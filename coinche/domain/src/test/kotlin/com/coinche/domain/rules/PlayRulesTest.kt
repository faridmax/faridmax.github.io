package com.coinche.domain.rules

import com.coinche.domain.card
import com.coinche.domain.cards
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.trickOf
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayRulesTest {

    private val hearts = TrumpMode.Trump(Suit.HEARTS)

    private fun legal(hand: List<com.coinche.domain.model.Card>, trick: com.coinche.domain.model.Trick, mode: TrumpMode = hearts, rules: GameRules = GameRules()) =
        PlayRules.legalCards(hand, trick, mode, rules).toSet()

    @Test
    fun `premiere carte du pli libre`() {
        val hand = cards("7♠", "V♥", "8♦")
        assertEquals(hand.toSet(), legal(hand, trickOf(Seat.SOUTH)))
    }

    @Test
    fun `obligation de fournir`() {
        assertEquals(setOf(card("7♠")), legal(cards("7♠", "V♥", "8♦"), trickOf(Seat.SOUTH, "A♠")))
    }

    @Test
    fun `obligation de couper si l'adversaire est maitre`() {
        assertEquals(cards("V♥", "7♥").toSet(), legal(cards("V♥", "7♥", "8♦"), trickOf(Seat.SOUTH, "A♠")))
    }

    @Test
    fun `obligation de surcouper`() {
        // Sud A♠, Est coupe du 8♥ : Nord (partenaire de Sud, mais Est est maître) doit surcouper.
        assertEquals(setOf(card("9♥")), legal(cards("7♥", "9♥", "R♦"), trickOf(Seat.SOUTH, "A♠", "8♥")))
    }

    @Test
    fun `sous-coupe obligatoire si on ne peut pas surcouper`() {
        assertEquals(cards("7♥", "9♥").toSet(), legal(cards("7♥", "9♥", "R♦"), trickOf(Seat.SOUTH, "A♠", "V♥")))
    }

    @Test
    fun `partenaire maitre - pas d'obligation de couper`() {
        val hand = cards("7♥", "R♦")
        assertEquals(hand.toSet(), legal(hand, trickOf(Seat.SOUTH, "A♠", "7♠")))
    }

    @Test
    fun `partenaire maitre - variante stricte`() {
        val strict = GameRules(partnerMasterFreesPlayer = false)
        assertEquals(setOf(card("7♥")), legal(cards("7♥", "R♦"), trickOf(Seat.SOUTH, "A♠", "7♠"), rules = strict))
    }

    @Test
    fun `atout demande - obligation de monter`() {
        assertEquals(setOf(card("V♥")), legal(cards("V♥", "A♥", "7♠"), trickOf(Seat.SOUTH, "9♥")))
    }

    @Test
    fun `tout atout - monter dans la couleur demandee`() {
        assertEquals(setOf(card("9♦")), legal(cards("9♦", "R♦", "A♠"), trickOf(Seat.SOUTH, "10♦"), TrumpMode.AllTrump))
    }

    @Test
    fun `sans atout - defausse libre`() {
        val hand = cards("V♥", "A♣")
        assertEquals(hand.toSet(), legal(hand, trickOf(Seat.SOUTH, "A♠"), TrumpMode.NoTrump))
    }
}
