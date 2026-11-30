package com.coinche.domain.stats

import com.coinche.domain.model.CoincheLevel
import com.coinche.domain.model.Contract
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Team
import com.coinche.domain.model.TeamScores
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.settings.GameSpeed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerStatsTest {

    private fun result(taker: Seat, made: Boolean, awarded: TeamScores, coinched: Boolean = false, capot: Team? = null) =
        RoundResult(
            contract = Contract(
                taker, ContractLevel.L100, TrumpMode.Trump(Suit.HEARTS),
                if (coinched) CoincheLevel.COINCHED else CoincheLevel.NONE,
            ),
            cardPoints = TeamScores.ZERO,
            announcementPoints = TeamScores.ZERO,
            belotePoints = TeamScores.ZERO,
            tricksWon = TeamScores.ZERO,
            capotTeam = capot,
            contractMade = made,
            awardedPoints = awarded,
        )

    @Test
    fun `contrat du joueur reussi`() {
        val s = PlayerStats().withRound(result(Seat.SOUTH, made = true, awarded = TeamScores(210, 52)))
        assertEquals(1, s.myContracts)
        assertEquals(1, s.myContractsMade)
        assertEquals(1, s.teamContractsMade)
        assertEquals(210, s.totalPointsScored)
        assertEquals(210, s.bestRoundScore)
    }

    @Test
    fun `contrat adverse coinche et mis dedans`() {
        val s = PlayerStats().withRound(result(Seat.EAST, made = false, awarded = TeamScores(360, 0), coinched = true))
        assertEquals(0, s.myContracts)
        assertEquals(1, s.opponentContractsSet)
        assertEquals(1, s.coinchesByTeam)
    }

    @Test
    fun `contrat du partenaire compte pour l'equipe, pas pour le joueur`() {
        val s = PlayerStats().withRound(result(Seat.NORTH, made = false, awarded = TeamScores(0, 260)))
        assertEquals(0, s.myContracts)
        assertEquals(1, s.teamContracts)
        assertEquals(0.0, s.teamContractRate)
    }

    @Test
    fun `parties et taux de victoire`() {
        val s = PlayerStats().withGame(won = true).withGame(won = false).withGame(won = true)
        assertEquals(3, s.gamesPlayed)
        assertEquals(2.0 / 3, s.winRate, 1e-9)
    }

    @Test
    fun `la vitesse rapide raccourcit toutes les temporisations`() {
        val fast = GameSpeed.FAST.timing
        val normal = GameSpeed.NORMAL.timing
        assertTrue(fast.botPlayDelayMs < normal.botPlayDelayMs)
        assertTrue(fast.trickDisplayMs < normal.trickDisplayMs)
    }
}
