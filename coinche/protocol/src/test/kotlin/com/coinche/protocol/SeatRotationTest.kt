package com.coinche.protocol

import com.coinche.domain.engine.GameAction
import com.coinche.domain.engine.GameReducer
import com.coinche.domain.engine.ReduceResult
import com.coinche.domain.engine.viewFor
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Team
import com.coinche.domain.model.TeamScores
import com.coinche.domain.model.TrumpMode
import com.coinche.protocol.mapper.SeatRotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SeatRotationTest {

    @Test
    fun `chaque joueur se voit en bas, son partenaire en face, l'ordre de jeu conserve`() {
        for (me in Seat.entries) {
            val r = SeatRotation(me)
            assertEquals(Seat.SOUTH, r.toView(me))
            assertEquals(Seat.NORTH, r.toView(me.partner))
            // Le joueur qui suit reste « le suivant » à l'écran.
            assertEquals(Seat.SOUTH.next(), r.toView(me.next()))
            Seat.entries.forEach { assertEquals(it, r.toReal(r.toView(it))) }
        }
    }

    @Test
    fun `assis a l'Est - mon equipe devient Nous`() {
        val r = SeatRotation(Seat.EAST)
        assertEquals(Team.NORTH_SOUTH, r.team(Team.EAST_WEST))
        assertEquals(TeamScores(northSouth = 300, eastWest = 120), r.scores(TeamScores(northSouth = 120, eastWest = 300)))
        assertEquals(TeamScores(1, 2), SeatRotation(Seat.NORTH).scores(TeamScores(1, 2)))
    }

    @Test
    fun `etat pivote - meme jeu jouable, enchères et contrat aux bonnes places`() {
        var s = assertIs<ReduceResult.Success>(GameReducer.reduce(GameState.initial(), GameAction.StartRound(Card.FULL_DECK))).state
        s = assertIs<ReduceResult.Success>(
            GameReducer.reduce(s, GameAction.PlaceBid(Seat.SOUTH, BidAction.Take(ContractLevel.L80, TrumpMode.Trump(Suit.HEARTS)))),
        ).state
        // Vu depuis l'Ouest (joueur suivant) : c'est à MOI (en bas) de parler, Sud réel est à ma droite (Est affiché).
        val r = SeatRotation(Seat.WEST)
        val view = r.state(s)
        assertEquals(Seat.SOUTH, view.currentSeat)
        assertEquals(s.hand(Seat.WEST), view.hand(Seat.SOUTH))
        assertEquals(Seat.EAST, view.bidding?.bids?.single()?.seat)
        assertEquals(s.viewFor(Seat.WEST).bidOptions, view.viewFor(Seat.SOUTH).bidOptions)
    }
}
