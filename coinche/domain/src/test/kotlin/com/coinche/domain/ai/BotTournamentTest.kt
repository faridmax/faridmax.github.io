package com.coinche.domain.ai

import com.coinche.domain.engine.Dealer
import com.coinche.domain.engine.GameAction
import com.coinche.domain.engine.GameReducer
import com.coinche.domain.engine.ReduceResult
import com.coinche.domain.engine.viewFor
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.rules.GameRules
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Tournoi : Nord-Sud joués par CoincheBot (Expert) contre Est-Ouest joués au hasard.
 * Vérifie que l'IA ne propose jamais de coup illégal et qu'elle bat nettement le hasard.
 * Sert aussi de banc d'essai pour calibrer les seuils (afficher state.scores / history).
 */
class BotTournamentTest {

    private fun play(bots: Map<Seat, BotStrategy>, rounds: Int, seed: Int): GameState {
        val random = Random(seed)
        val dealer = Dealer(random)
        var state = GameState.initial(rules = GameRules(targetScore = Int.MAX_VALUE))
        repeat(rounds) {
            state = assertIs<ReduceResult.Success>(GameReducer.reduce(state, GameAction.StartRound(dealer.newDeck()))).state
            while (true) {
                val seat = state.currentSeat
                val action = when (state.phase) {
                    GamePhase.Bidding -> GameAction.PlaceBid(seat, bots.getValue(seat).chooseBid(state.viewFor(seat)))
                    GamePhase.Playing -> GameAction.PlayCard(seat, bots.getValue(seat).chooseCard(state.viewFor(seat)))
                    is GamePhase.TrickCompleted -> GameAction.CollectTrick
                    else -> break
                }
                val result = GameReducer.reduce(state, action)
                state = assertIs<ReduceResult.Success>(result, "Coup refusé : $action").state
            }
        }
        return state
    }

    @Test
    fun `l'IA bat le hasard`() {
        val random = Random(1)
        val smart = CoincheBot(BotLevel.EXPERT, random)
        val dumb = RandomBot(random)
        val bots = mapOf(Seat.SOUTH to smart, Seat.NORTH to smart, Seat.EAST to dumb, Seat.WEST to dumb)

        val state = play(bots, rounds = 300, seed = 2024)
        assertTrue(
            state.scores.northSouth > state.scores.eastWest * 3 / 2,
            "IA ${state.scores.northSouth} vs hasard ${state.scores.eastWest}",
        )
    }

    @Test
    fun `quatre IA - aucun coup illegal et des contrats varies`() {
        val random = Random(3)
        val bots = Seat.entries.associateWith { CoincheBot(BotLevel.EXPERT, random) }
        val state = play(bots, rounds = 300, seed = 99)
        assertTrue(state.history.isNotEmpty())
        val modes = state.history.map { it.contract.trumpMode }.toSet()
        assertTrue(modes.size >= 3, "Modes joués : $modes")
    }
}
