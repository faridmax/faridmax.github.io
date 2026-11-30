package com.coinche.domain.engine

import com.coinche.domain.cards
import com.coinche.domain.model.AnnouncementType
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Team
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.rules.GameRules
import com.coinche.domain.rules.PlayRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Annonces au premier pli : le joueur déclare avec un bouton, les bots d'office,
 * comparaison à la fin du premier pli, et seules les annonces déclarées comptent.
 */
class AnnouncementFlowTest {

    // Donneur Est → distribution 3-2-3 à Sud, Ouest, Nord, Est. Paquet construit pour que seuls
    // Sud (Cinquante à cœur : 7-8-9-10♥) et Ouest (Tierce à pique : V-D-R♠) aient une annonce.
    private val south = cards("7♥", "8♥", "9♥", "10♥", "A♣", "7♣", "A♦", "9♠")
    private val west = cards("V♠", "D♠", "R♠", "8♣", "D♣", "7♦", "10♦", "A♥")
    private val north = cards("V♥", "R♥", "7♠", "10♠", "9♣", "R♣", "8♦", "V♦")
    private val east = cards("D♥", "8♠", "A♠", "10♣", "V♣", "9♦", "D♦", "R♦")

    private fun deck(): List<Card> {
        val hands = mapOf(Seat.SOUTH to south.toMutableList(), Seat.WEST to west.toMutableList(),
            Seat.NORTH to north.toMutableList(), Seat.EAST to east.toMutableList())
        val deck = mutableListOf<Card>()
        for (packet in listOf(3, 2, 3)) for (seat in listOf(Seat.SOUTH, Seat.WEST, Seat.NORTH, Seat.EAST)) {
            repeat(packet) { deck += hands.getValue(seat).removeAt(0) }
        }
        return deck
    }

    /** Première carte jouable de [seat] dans le pli en cours. */
    private fun GameState.legal(seat: Seat): Card =
        PlayRules.legalCards(hand(seat), checkNotNull(currentTrick), checkNotNull(contract).trumpMode, rules).first()

    private fun GameState.apply(action: GameAction): Pair<GameState, List<GameEvent>> {
        val r = assertIs<ReduceResult.Success>(GameReducer.reduce(this, action), "Refusé : $action")
        return r.state to r.events
    }

    /** Sud prend 80 ♣, tout le monde passe : on arrive au premier pli, Sud entame. */
    private fun toFirstTrick(rules: GameRules = GameRules()): GameState {
        var s = GameState.initial(rules = rules).apply(GameAction.StartRound(deck())).first
        s = s.apply(GameAction.PlaceBid(Seat.SOUTH, BidAction.Take(ContractLevel.L80, TrumpMode.Trump(Suit.CLUBS)))).first
        repeat(3) { s = s.apply(GameAction.PlaceBid(s.currentSeat, BidAction.Pass)).first }
        assertEquals(GamePhase.Playing, s.phase)
        assertEquals(Seat.SOUTH, s.currentSeat)
        return s
    }

    @Test
    fun `annonces detectees mais cachees tant qu'elles ne sont pas declarees`() {
        val s = toFirstTrick()
        assertEquals(listOf(AnnouncementType.CINQUANTE), s.pendingAnnouncements(Seat.SOUTH).map { it.type })
        // Ouest ne voit pas l'annonce non déclarée de Sud
        assertTrue(s.viewFor(Seat.WEST).announcements.none { it.seat == Seat.SOUTH })
    }

    @Test
    fun `le joueur declare, le bot declare en jouant, la meilleure annonce gagne`() {
        var s = toFirstTrick()
        val (declared, events) = s.apply(GameAction.DeclareAnnouncements(Seat.SOUTH))
        s = declared
        val ev = assertIs<GameEvent.AnnouncementsDeclared>(events.single())
        assertEquals(AnnouncementType.CINQUANTE, ev.announcements.single().type)

        // Sud entame, Ouest (bot) déclare sa Tierce en posant sa carte
        s = s.apply(GameAction.PlayCard(Seat.SOUTH, s.hand(Seat.SOUTH).first { it.suit == Suit.CLUBS })).first
        val (afterWest, westEvents) = s.apply(GameAction.PlayCard(Seat.WEST, s.legal(Seat.WEST)))
        s = afterWest
        assertTrue(westEvents.any { it is GameEvent.AnnouncementsDeclared && it.seat == Seat.WEST })
        s = s.apply(GameAction.PlayCard(Seat.NORTH, s.legal(Seat.NORTH))).first
        s = s.apply(GameAction.PlayCard(Seat.EAST, s.legal(Seat.EAST))).first

        // Fin du premier pli : la Cinquante (50) bat la Tierce (20) → Nous marquons 50
        val (_, collectEvents) = s.apply(GameAction.CollectTrick)
        val compared = assertIs<GameEvent.AnnouncementsCompared>(collectEvents.first { it is GameEvent.AnnouncementsCompared })
        assertEquals(Team.NORTH_SOUTH, compared.winner)
        assertEquals(50, compared.points.northSouth)
        assertEquals(0, compared.points.eastWest)
    }

    @Test
    fun `jouer sans annoncer fait perdre l'annonce`() {
        var s = toFirstTrick()
        val (next, events) = s.apply(GameAction.PlayCard(Seat.SOUTH, s.hand(Seat.SOUTH).first { it.suit == Suit.CLUBS }))
        s = next
        assertTrue(events.any { it is GameEvent.AnnouncementsForfeited && it.seat == Seat.SOUTH })
        assertTrue(s.announcements.none { it.seat == Seat.SOUTH && !it.type.isBelote })
        // Trop tard pour annoncer
        assertIs<ReduceResult.Invalid>(GameReducer.reduce(s, GameAction.DeclareAnnouncements(Seat.SOUTH)))
    }

    @Test
    fun `option annonces automatiques`() {
        var s = toFirstTrick(GameRules(autoDeclareAnnouncements = true))
        val (next, events) = s.apply(GameAction.PlayCard(Seat.SOUTH, s.hand(Seat.SOUTH).first { it.suit == Suit.CLUBS }))
        s = next
        assertTrue(events.any { it is GameEvent.AnnouncementsDeclared && it.seat == Seat.SOUTH })
        assertTrue(s.announcements.any { it.seat == Seat.SOUTH && it.declared })
    }

    @Test
    fun `seules les annonces declarees comptent au score`() {
        val s = toFirstTrick()
        assertFalse(s.announcements.first { it.seat == Seat.SOUTH }.counts)
        val declared = s.apply(GameAction.DeclareAnnouncements(Seat.SOUTH)).first
        assertTrue(declared.announcements.first { it.seat == Seat.SOUTH }.counts)
    }
}
