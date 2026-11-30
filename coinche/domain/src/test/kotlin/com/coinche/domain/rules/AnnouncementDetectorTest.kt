package com.coinche.domain.rules

import com.coinche.domain.cards
import com.coinche.domain.model.Announcement
import com.coinche.domain.model.AnnouncementType
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Team
import com.coinche.domain.model.TrumpMode
import kotlin.test.Test
import kotlin.test.assertEquals

class AnnouncementDetectorTest {

    private fun types(list: List<Announcement>) = list.map { it.type }.toSet()

    @Test
    fun `cent et carre de valets`() {
        val hand = cards("7♠", "8♠", "9♠", "10♠", "V♠", "V♥", "V♦", "V♣")
        val found = AnnouncementDetector.detect(Seat.SOUTH, hand, TrumpMode.Trump(Suit.CLUBS))
        assertEquals(setOf(AnnouncementType.CENT, AnnouncementType.CARRE_JACKS), types(found))
    }

    @Test
    fun `tierce et belote a l'atout`() {
        val hand = cards("R♥", "D♥", "V♥", "7♠", "9♣", "A♦", "8♦", "10♣")
        val found = AnnouncementDetector.detect(Seat.SOUTH, hand, TrumpMode.Trump(Suit.HEARTS))
        assertEquals(setOf(AnnouncementType.TIERCE, AnnouncementType.BELOTE), types(found))
    }

    @Test
    fun `pas de belote en sans atout, une par couleur en tout atout`() {
        val hand = cards("R♥", "D♥", "R♠", "D♠", "7♣", "9♣", "A♦", "8♦")
        assertEquals(0, AnnouncementDetector.belote(Seat.SOUTH, hand, TrumpMode.NoTrump).size)
        assertEquals(2, AnnouncementDetector.belote(Seat.SOUTH, hand, TrumpMode.AllTrump).size)
    }

    @Test
    fun `seule la meilleure annonce fait marquer son equipe`() {
        val announcements = listOf(
            Announcement(Seat.EAST, AnnouncementType.TIERCE, cards("A♠", "R♠", "D♠")),
            Announcement(Seat.NORTH, AnnouncementType.CINQUANTE, cards("7♦", "8♦", "9♦", "10♦")),
        )
        assertEquals(Team.NORTH_SOUTH, AnnouncementDetector.winningTeam(announcements, TrumpMode.NoTrump, Seat.SOUTH))
    }

    @Test
    fun `a egalite la tierce la plus haute l'emporte`() {
        val announcements = listOf(
            Announcement(Seat.SOUTH, AnnouncementType.TIERCE, cards("7♦", "8♦", "9♦")),
            Announcement(Seat.WEST, AnnouncementType.TIERCE, cards("D♠", "R♠", "A♠")),
        )
        assertEquals(Team.EAST_WEST, AnnouncementDetector.winningTeam(announcements, TrumpMode.NoTrump, Seat.SOUTH))
    }
}
