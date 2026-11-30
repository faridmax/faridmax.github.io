package com.coinche.protocol

import com.coinche.domain.engine.GameAction
import com.coinche.domain.engine.GameReducer
import com.coinche.domain.engine.ReduceResult
import com.coinche.domain.model.Card
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.multiplayer.MultiplayerError
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomState
import com.coinche.domain.rules.GameRules
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.RejectionDto
import com.coinche.protocol.mapper.GameStateMapper
import com.coinche.protocol.mapper.RoomMapper
import com.coinche.protocol.mapper.RoomStateAssembler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class RoomStateAssemblerTest {

    private val code = RoomCode("COIN42")
    private val me = PlayerId("uidA")
    private val seats = mapOf("SOUTH" to RoomMapper.claimSeat(me, "Farid", 1))
    private val members = mapOf("uidA" to MemberDto("Farid", 1))

    @Test
    fun `salon absent - ferme`() {
        val state = RoomStateAssembler.assemble(code, me, null, emptyMap(), emptyMap(), emptyMap(), null, null)
        assertIs<MultiplayerError.RoomNotFound>(assertIs<RoomState.Closed>(state).reason)
    }

    @Test
    fun `salle d'attente - mon siege et mon statut d'hote`() {
        val meta = RoomMapper.newMeta(code, me, GameRules(), 1)
        val lobby = assertIs<RoomState.Lobby>(RoomStateAssembler.assemble(code, me, meta, seats, members, emptyMap(), null, null))
        assertEquals(Seat.SOUTH, lobby.mySeat)
        assertEquals(true, lobby.isHost)
    }

    @Test
    fun `partie en cours - vue masquee, mon tour, refus seulement pour l'etat courant`() {
        val dealt = assertIs<ReduceResult.Success>(GameReducer.reduce(GameState.initial(), GameAction.StartRound(Card.FULL_DECK))).state
        val meta = RoomMapper.newMeta(code, me, GameRules(), 1).copy(status = "PLAYING")
        val public = GameStateMapper.toPublic(dealt, stateVersion = 5)
        val hand = GameStateMapper.toHands(dealt).getValue("SOUTH")

        val current = mapOf("SOUTH" to RejectionDto("Carte non autorisée", stateVersion = 5))
        val game = assertIs<RoomState.InGame>(
            RoomStateAssembler.assemble(code, me, meta, seats, members, emptyMap(), public, hand, current),
        )
        assertEquals(Seat.SOUTH, game.mySeat)
        assertEquals(true, game.isMyTurn)
        assertEquals(dealt.hand(Seat.SOUTH), game.game.hand(Seat.SOUTH))
        assertEquals(8, game.game.hand(Seat.NORTH).size)
        assertEquals("Carte non autorisée", game.rejection)

        val old = mapOf("SOUTH" to RejectionDto("Carte non autorisée", stateVersion = 4))
        val later = assertIs<RoomState.InGame>(
            RoomStateAssembler.assemble(code, me, meta, seats, members, emptyMap(), public, hand, old),
        )
        assertNull(later.rejection)
    }
}
