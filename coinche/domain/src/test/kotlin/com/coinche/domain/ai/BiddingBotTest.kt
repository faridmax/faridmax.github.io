package com.coinche.domain.ai

import com.coinche.domain.cards
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BiddingBotTest {

    private val hearts = TrumpMode.Trump(Suit.HEARTS)

    @Test
    fun `ouvre a coeur avec valet neuf as`() {
        val view = biddingView(Seat.SOUTH, cards("V♥", "9♥", "A♥", "7♥", "A♠", "7♠", "8♦", "9♣"), opener = Seat.SOUTH)
        val take = assertIs<BidAction.Take>(BiddingBot.choose(view))
        assertEquals(hearts, take.trumpMode)
        assertTrue(take.level >= ContractLevel.L100)
    }

    @Test
    fun `passe avec une main faible`() {
        val view = biddingView(Seat.SOUTH, cards("7♠", "8♠", "9♦", "10♦", "D♣", "8♣", "7♥", "R♥"), opener = Seat.SOUTH)
        assertEquals(BidAction.Pass, BiddingBot.choose(view))
    }

    @Test
    fun `soutient le partenaire avec deux as`() {
        // Ordre : Nord → Est → Sud. Nord ouvre 80 ♥, Est passe, Sud a deux As et pas de cœur.
        val view = biddingView(
            Seat.SOUTH, cards("A♠", "7♠", "A♦", "8♦", "7♣", "8♣", "9♣", "10♣"), opener = Seat.NORTH,
            BidAction.Take(ContractLevel.L80, hearts), BidAction.Pass,
        )
        assertEquals(BidAction.Take(ContractLevel.L100, hearts), BiddingBot.choose(view))
    }

    @Test
    fun `coinche un 140 adverse avec valet et neuf d'atout`() {
        // Ordre : Ouest → Nord → Est → Sud. Ouest prend 140 ♠, Nord et Est passent, Sud a V♠ 9♠ 7♠ + deux As.
        val view = biddingView(
            Seat.SOUTH, cards("V♠", "9♠", "7♠", "A♥", "A♦", "7♣", "8♣", "9♣"), opener = Seat.WEST,
            BidAction.Take(ContractLevel.L140, TrumpMode.Trump(Suit.SPADES)), BidAction.Pass, BidAction.Pass,
        )
        assertEquals(BidAction.Coinche, BiddingBot.choose(view))
    }

    @Test
    fun `ne soutient pas deux fois le meme contrat`() {
        // Sud ouvre 80 ♥, Ouest passe, Nord monte à 100 ♥, Est passe : Sud ne doit pas relancer en boucle.
        val view = biddingView(
            Seat.SOUTH, cards("7♥", "8♥", "A♠", "7♠", "A♦", "8♦", "7♣", "8♣"), opener = Seat.SOUTH,
            BidAction.Take(ContractLevel.L80, hearts), BidAction.Pass,
            BidAction.Take(ContractLevel.L100, hearts), BidAction.Pass,
        )
        assertEquals(BidAction.Pass, BiddingBot.choose(view))
    }
}
