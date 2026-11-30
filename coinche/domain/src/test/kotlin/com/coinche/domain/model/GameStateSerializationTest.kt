package com.coinche.domain.model

import com.coinche.domain.ai.BotLevel
import com.coinche.domain.ai.CoincheBot
import com.coinche.domain.engine.Dealer
import com.coinche.domain.engine.GameAction
import com.coinche.domain.engine.GameReducer
import com.coinche.domain.engine.ReduceResult
import com.coinche.domain.engine.viewFor
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * La sauvegarde doit restituer l'état à l'identique, à chaque étape d'une donne
 * (enchères, pli en cours, pli complet, fin de donne) : on sérialise après chaque action.
 */
class GameStateSerializationTest {

    private val json = Json { encodeDefaults = true }

    private fun roundTrip(state: GameState) {
        val decoded = json.decodeFromString(GameState.serializer(), json.encodeToString(GameState.serializer(), state))
        assertEquals(state, decoded)
    }

    @Test
    fun `aller-retour JSON a chaque etape de plusieurs donnes`() {
        val random = Random(11)
        val dealer = Dealer(random)
        val bot = CoincheBot(BotLevel.EXPERT, random)
        var state = GameState.initial()
        roundTrip(state)

        repeat(5) {
            state = assertIs<ReduceResult.Success>(GameReducer.reduce(state, GameAction.StartRound(dealer.newDeck()))).state
            while (true) {
                roundTrip(state)
                val seat = state.currentSeat
                val action = when (state.phase) {
                    GamePhase.Bidding -> GameAction.PlaceBid(seat, bot.chooseBid(state.viewFor(seat)))
                    GamePhase.Playing -> GameAction.PlayCard(seat, bot.chooseCard(state.viewFor(seat)))
                    is GamePhase.TrickCompleted -> GameAction.CollectTrick
                    else -> break
                }
                state = assertIs<ReduceResult.Success>(GameReducer.reduce(state, action)).state
            }
            roundTrip(state)
        }
    }

    @Test
    fun `les modes et actions polymorphes sont preserves`() {
        val modes = TrumpMode.ALL
        val decoded = modes.map { json.decodeFromString(TrumpMode.serializer(), json.encodeToString(TrumpMode.serializer(), it)) }
        assertEquals(modes, decoded)

        val actions = listOf(BidAction.Pass, BidAction.Coinche, BidAction.Surcoinche, BidAction.Take(ContractLevel.CAPOT, TrumpMode.AllTrump))
        assertEquals(actions, actions.map { json.decodeFromString(BidAction.serializer(), json.encodeToString(BidAction.serializer(), it)) })
    }
}
