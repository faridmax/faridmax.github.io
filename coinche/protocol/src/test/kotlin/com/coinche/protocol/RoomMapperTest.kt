package com.coinche.protocol

import com.coinche.domain.engine.GameAction
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomStatus
import com.coinche.domain.rules.GameRules
import com.coinche.domain.rules.ScoringMode
import com.coinche.protocol.dto.ActionDto
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.PresenceDto
import com.coinche.protocol.mapper.ProtocolException
import com.coinche.protocol.mapper.RoomMapper
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoomMapperTest {

    private val code = RoomCode("COIN42")
    private val farid = PlayerId("uidA")
    private val julie = PlayerId("uidB")

    @Test
    fun `code de salon - saisie normalisee, generation sans caracteres ambigus`() {
        assertEquals(RoomCode("COIN42"), RoomCode.parse(" coin 42 "))
        assertNull(RoomCode.parse("COIN4"))
        assertNull(RoomCode.parse("COIN-42"))
        val random = Random(1)
        repeat(200) {
            val c = RoomCode.random(random).value
            assertEquals(6, c.length)
            assertTrue(c.none { it in "01ILO" }, "Code ambigu : $c")
        }
    }

    @Test
    fun `salon - meta, sieges, membres et presence vers le domaine`() {
        val rules = GameRules(targetScore = 1500, scoringMode = ScoringMode.ANNOUNCED_ONLY)
        val meta = RoomMapper.newMeta(code, farid, rules, now = 10)
        val seats = mapOf(
            "SOUTH" to RoomMapper.claimSeat(farid, "Farid", now = 11),
            "NORTH" to RoomMapper.claimSeat(julie, "Julie", now = 12),
        )
        val members = mapOf("uidB" to MemberDto("Julie", 12), "uidA" to MemberDto("Farid", 10))
        val presence = mapOf("uidA" to PresenceDto(online = true, lastChanged = 13))

        val room = RoomMapper.room(code, meta, seats, members, presence)

        assertEquals(RoomStatus.LOBBY, room.status)
        assertEquals(rules, room.rules)
        assertEquals(Seat.SOUTH, room.seatOf(farid))
        assertEquals(Seat.NORTH, room.seatOf(julie))
        assertTrue(room.isFree(Seat.EAST))
        assertEquals(listOf("Farid", "Julie"), room.members.map { it.name })
        assertTrue(room.members.first().online)
        assertFalse(room.members.last().online)
        assertTrue(room.canStart(farid, fillWithBots = true))
        assertFalse(room.canStart(farid, fillWithBots = false)) // 2 humains seulement
        assertFalse(room.canStart(julie, fillWithBots = true)) // pas l'hôte
    }

    @Test
    fun `intentions de jeu - client vers arbitre`() {
        val take = BidAction.Take(ContractLevel.L110, TrumpMode.AllTrump)
        assertEquals(
            GameAction.PlaceBid(Seat.SOUTH, take),
            RoomMapper.toGameAction(RoomMapper.bidAction(farid, Seat.SOUTH, 7, take, now = 1)),
        )
        listOf(BidAction.Pass, BidAction.Coinche, BidAction.Surcoinche).forEach { a ->
            assertEquals(GameAction.PlaceBid(Seat.NORTH, a), RoomMapper.toGameAction(RoomMapper.bidAction(julie, Seat.NORTH, 7, a, 1)))
        }
        val card = Card(Suit.SPADES, Rank.JACK)
        val play = RoomMapper.playAction(farid, Seat.SOUTH, 9, card, now = 1)
        assertEquals("JS", play.card)
        assertEquals(GameAction.PlayCard(Seat.SOUTH, card), RoomMapper.toGameAction(play))
        assertEquals(
            GameAction.DeclareAnnouncements(Seat.SOUTH),
            RoomMapper.toGameAction(RoomMapper.declareAction(farid, Seat.SOUTH, 9, now = 1)),
        )
        assertNull(RoomMapper.toGameAction(RoomMapper.startAction(farid, fillWithBots = true, now = 1)))
    }

    @Test
    fun `intentions invalides - rejetees proprement`() {
        assertFailsWith<ProtocolException> { RoomMapper.toGameAction(ActionDto(type = "PLAY", seat = "SOUTH", card = "ZZ")) }
        assertFailsWith<ProtocolException> { RoomMapper.toGameAction(ActionDto(type = "PLAY", seat = "MIDDLE", card = "JS")) }
        assertFailsWith<ProtocolException> { RoomMapper.toGameAction(ActionDto(type = "BID", seat = "SOUTH", bidType = "TAKE", level = "L85", mode = "H")) }
        assertFailsWith<ProtocolException> { RoomMapper.toGameAction(ActionDto(type = "CHEAT", seat = "SOUTH")) }
    }
}
