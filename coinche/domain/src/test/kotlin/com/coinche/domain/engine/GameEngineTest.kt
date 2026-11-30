package com.coinche.domain.engine

import com.coinche.domain.ai.RandomBot
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class GameEngineTest {

    @Test
    fun `les bots jouent jusqu'au tour de l'humain`() = runTest {
        val random = Random(7)
        val bots = listOf(Seat.EAST, Seat.NORTH, Seat.WEST).associateWith { RandomBot(random) }
        val engine = GameEngine(backgroundScope, bots, Dealer(random))

        // advanceUntilIdle() ignore les tâches de backgroundScope : on avance l'horloge virtuelle.
        engine.newGame()
        advanceTimeBy(60_000)
        runCurrent()
        assertTrue(engine.state.value.isHumanTurn) // Sud ouvre les enchères

        val result = engine.placeBid(BidAction.Take(ContractLevel.L80, TrumpMode.Trump(Suit.HEARTS)))
        assertIs<ReduceResult.Success>(result)
        advanceTimeBy(60_000)
        runCurrent()

        val s = engine.state.value
        // Soit les enchères reviennent à Sud, soit on joue et Sud (qui suit le donneur Est) entame.
        assertTrue(s.isHumanTurn || s.phase is GamePhase.RoundOver || s.phase == GamePhase.Redeal)
    }
}
