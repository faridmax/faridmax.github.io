package com.coinche.domain.ai

import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BotNamesTest {

    @Test
    fun `trois prenoms differents, jamais celui d'un joueur`() {
        repeat(300) { seed ->
            val names = BotNames.pick(3, taken = listOf("karim", "Léa"), random = Random(seed))
            assertEquals(3, names.toSet().size)
            assertTrue("Karim" !in names && "Léa" !in names)
            assertTrue(names.all(BotNames::isKnown))
        }
    }

    @Test
    fun `les bots de la partie portent les noms donnes`() {
        val state = GameState.initial("Moi", botNames = mapOf(Seat.NORTH to "Yasmine", Seat.EAST to "Hugo"))
        assertEquals("Moi", state.player(Seat.SOUTH).name)
        assertEquals("Yasmine", state.player(Seat.NORTH).name)
        assertEquals("Hugo", state.player(Seat.EAST).name)
        assertEquals("Ouest", state.player(Seat.WEST).name)
    }
}
