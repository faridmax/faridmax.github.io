package com.coinche.domain

import com.coinche.domain.model.Seat
import com.coinche.domain.model.Team
import com.coinche.domain.multiplayer.FriendCode
import com.coinche.domain.multiplayer.TokenRules
import com.coinche.domain.stats.PlayerStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TokenRulesTest {

    @Test
    fun `deux humains gagnants partagent le pot`() {
        assertEquals(
            mapOf(Seat.SOUTH to 2, Seat.NORTH to 2),
            TokenRules.payouts(Seat.entries.toSet(), Team.NORTH_SOUTH),
        )
    }

    @Test
    fun `avec un bot partenaire, le joueur recoit la totalite`() {
        assertEquals(
            mapOf(Seat.SOUTH to 4),
            TokenRules.payouts(setOf(Seat.SOUTH, Seat.EAST), Team.NORTH_SOUTH),
        )
    }

    @Test
    fun `deux bots gagnants - personne n'est paye`() {
        assertEquals(emptyMap(), TokenRules.payouts(setOf(Seat.SOUTH, Seat.NORTH), Team.EAST_WEST))
    }

    @Test
    fun `une etoile au depart puis une toutes les dix victoires`() {
        assertEquals(1, PlayerStats().stars)
        assertEquals(1, PlayerStats(gamesWon = 9).stars)
        assertEquals(1, PlayerStats(gamesWon = 9).winsToNextStar)
        assertEquals(2, PlayerStats(gamesWon = 10).stars)
        assertEquals(10, PlayerStats(gamesWon = 10).winsToNextStar)
        assertEquals(4, PlayerStats(gamesWon = 35).stars)
    }

    @Test
    fun `code ami - saisie tolerante`() {
        assertEquals("ABCD2345", FriendCode.parse(" abcd-2345 "))
        assertNull(FriendCode.parse("ABC"))
    }
}
