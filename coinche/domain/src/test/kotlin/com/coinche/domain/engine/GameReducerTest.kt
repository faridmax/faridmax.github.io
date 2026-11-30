package com.coinche.domain.engine

import com.coinche.domain.ai.RandomBot
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.rules.CardValues
import com.coinche.domain.rules.GameRules
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GameReducerTest {

    private fun GameState.apply(action: GameAction): GameState =
        assertIs<ReduceResult.Success>(GameReducer.reduce(this, action), "Refusé : $action").state

    @Test
    fun `distribution 3-2-3 de 8 cartes chacun, Sud parle en premier`() {
        val s = GameState.initial().apply(GameAction.StartRound(Card.FULL_DECK))
        assertEquals(GamePhase.Bidding, s.phase)
        Seat.entries.forEach { assertEquals(8, s.hand(it).size) }
        assertEquals(Seat.SOUTH, s.currentSeat) // donneur Est → Sud entame les enchères
        assertEquals(Card.FULL_DECK.take(3), s.hand(Seat.SOUTH).take(3))
    }

    @Test
    fun `actions hors tour ou illegales refusees sans modifier l'etat`() {
        val s = GameState.initial().apply(GameAction.StartRound(Card.FULL_DECK))
        assertIs<ReduceResult.Invalid>(GameReducer.reduce(s, GameAction.PlaceBid(Seat.EAST, BidAction.Pass)))
        assertIs<ReduceResult.Invalid>(GameReducer.reduce(s, GameAction.PlaceBid(Seat.SOUTH, BidAction.Coinche)))
        assertIs<ReduceResult.Invalid>(GameReducer.reduce(s, GameAction.PlayCard(Seat.SOUTH, s.hand(Seat.SOUTH).first())))
    }

    @Test
    fun `quatre passes - redistribution et le donneur tourne`() {
        var s = GameState.initial().apply(GameAction.StartRound(Card.FULL_DECK))
        repeat(4) { s = s.apply(GameAction.PlaceBid(s.currentSeat, BidAction.Pass)) }
        assertEquals(GamePhase.Redeal, s.phase)
        s = s.apply(GameAction.StartRound(Card.FULL_DECK))
        assertEquals(Seat.SOUTH, s.dealer)
        assertEquals(Seat.WEST, s.currentSeat)
    }

    @Test
    fun `contrat etabli - l'entame revient au joueur apres le donneur`() {
        var s = GameState.initial().apply(GameAction.StartRound(Card.FULL_DECK))
        s = s.apply(GameAction.PlaceBid(Seat.SOUTH, BidAction.Pass))
        s = s.apply(GameAction.PlaceBid(Seat.WEST, BidAction.Take(ContractLevel.L80, TrumpMode.Trump(Suit.SPADES))))
        repeat(3) { s = s.apply(GameAction.PlaceBid(s.currentSeat, BidAction.Pass)) }
        assertEquals(GamePhase.Playing, s.phase)
        assertEquals(Seat.WEST, s.contract?.taker)
        assertEquals(Seat.SOUTH, s.currentSeat)
    }

    /** Simulation : 300 donnes jouées par des bots aléatoires via le reducer, avec vérification des invariants. */
    @Test
    fun `simulation de donnes aleatoires - invariants`() {
        val random = Random(42)
        val dealer = Dealer(random)
        val bot = RandomBot(random)
        var state = GameState.initial(rules = GameRules(targetScore = Int.MAX_VALUE))
        var playedRounds = 0

        repeat(300) {
            state = state.apply(GameAction.StartRound(dealer.newDeck()))
            while (true) {
                val phase = state.phase
                val action = when (phase) {
                    GamePhase.Bidding ->
                        GameAction.PlaceBid(state.currentSeat, bot.chooseBid(state.viewFor(state.currentSeat)))
                    GamePhase.Playing ->
                        GameAction.PlayCard(state.currentSeat, bot.chooseCard(state.viewFor(state.currentSeat)))
                    is GamePhase.TrickCompleted -> GameAction.CollectTrick
                    else -> break
                }
                state = state.apply(action)
            }

            when (val phase = state.phase) {
                GamePhase.Redeal -> Unit
                is GamePhase.RoundOver -> {
                    playedRounds++
                    val r = phase.result
                    assertEquals(8, r.tricksWon.northSouth + r.tricksWon.eastWest)
                    val total = r.cardPoints.northSouth + r.cardPoints.eastWest
                    assertEquals(if (r.capotTeam != null) 250 else CardValues.ROUND_POINTS_TOTAL, total)
                    Seat.entries.forEach { assertTrue(state.hand(it).isEmpty()) }
                }
                else -> error("Phase inattendue : $phase")
            }
        }
        assertTrue(playedRounds > 0)
        assertEquals(playedRounds, state.history.size)
    }
}
