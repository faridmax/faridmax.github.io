package com.coinche.domain.rules

import com.coinche.domain.cards
import com.coinche.domain.model.Announcement
import com.coinche.domain.model.AnnouncementType
import com.coinche.domain.model.CoincheLevel
import com.coinche.domain.model.CompletedTrick
import com.coinche.domain.model.Contract
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Team
import com.coinche.domain.model.Trick
import com.coinche.domain.model.TrumpMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScoreCalculatorTest {

    private val hearts = TrumpMode.Trump(Suit.HEARTS)

    /** 8 plis fabriqués : seuls le gagnant et les points comptent pour le calcul. */
    private fun tricks(vararg wins: Pair<Seat, Int>): List<CompletedTrick> {
        require(wins.size == 8 && wins.sumOf { it.second } == 162)
        return wins.mapIndexed { i, (seat, pts) -> CompletedTrick(Trick(seat), seat, pts, isLast = i == 7) }
    }

    private val ns110 = tricks(
        Seat.SOUTH to 30, Seat.NORTH to 20, Seat.SOUTH to 20, Seat.NORTH to 20, Seat.SOUTH to 20,
        Seat.EAST to 20, Seat.WEST to 16, Seat.EAST to 16,
    ) // NS 110, EO 52

    private fun compute(contract: Contract, t: List<CompletedTrick>, ann: List<Announcement> = emptyList(), rules: GameRules = GameRules()) =
        ScoreCalculator.compute(contract, t, ann, rules, Seat.SOUTH)

    @Test
    fun `contrat reussi non coinche`() {
        val r = compute(Contract(Seat.SOUTH, ContractLevel.L100, hearts), ns110)
        assertTrue(r.contractMade)
        assertEquals(210, r.awardedPoints[Team.NORTH_SOUTH])
        assertEquals(52, r.awardedPoints[Team.EAST_WEST])
    }

    @Test
    fun `contrat coinche chute - la defense prend tout, la belote reste a son detenteur`() {
        val contract = Contract(Seat.SOUTH, ContractLevel.L120, hearts, CoincheLevel.COINCHED)
        val belote = Announcement(Seat.SOUTH, AnnouncementType.BELOTE, cards("R♥", "D♥"))
        val r = compute(contract, ns110, listOf(belote)) // 110 + 20 de belote = 130 ≥ 120 → réussi !
        assertTrue(r.contractMade)

        val r2 = compute(contract.copy(level = ContractLevel.L140), ns110, listOf(belote)) // 130 < 140 → chute
        assertFalse(r2.contractMade)
        assertEquals(160 + 280, r2.awardedPoints[Team.EAST_WEST])
        assertEquals(20, r2.awardedPoints[Team.NORTH_SOUTH])
    }

    @Test
    fun `capot realise sans l'avoir annonce`() {
        val allNs = tricks(*Array(7) { Seat.SOUTH to 20 }, Seat.NORTH to 22)
        val r = compute(Contract(Seat.SOUTH, ContractLevel.L80, hearts), allNs)
        assertEquals(Team.NORTH_SOUTH, r.capotTeam)
        assertEquals(250 + 80, r.awardedPoints[Team.NORTH_SOUTH])
    }

    @Test
    fun `generale - le partenaire ne doit prendre aucun pli`() {
        val allNs = tricks(*Array(7) { Seat.SOUTH to 20 }, Seat.NORTH to 22)
        assertFalse(compute(Contract(Seat.SOUTH, ContractLevel.GENERALE, hearts), allNs).contractMade)
        assertTrue(compute(Contract(Seat.SOUTH, ContractLevel.CAPOT, hearts), allNs).contractMade)
    }

    @Test
    fun `le preneur doit faire au moins 82 points de plis, annonces non comprises`() {
        val ns66 = tricks(
            Seat.SOUTH to 30, Seat.NORTH to 20, Seat.SOUTH to 16,
            Seat.EAST to 20, Seat.WEST to 20, Seat.EAST to 20, Seat.WEST to 20, Seat.EAST to 16,
        ) // NS 66, EO 96
        val belote = Announcement(Seat.SOUTH, AnnouncementType.BELOTE, cards("R♥", "D♥"))
        // 66 + 20 de belote = 86 ≥ 80, mais moins de 82 points de plis → chute
        val r = compute(Contract(Seat.SOUTH, ContractLevel.L80, hearts), ns66, listOf(belote))
        assertFalse(r.contractMade)
        assertEquals(160 + 80, r.awardedPoints[Team.EAST_WEST])

        val ns81 = tricks(
            Seat.SOUTH to 30, Seat.NORTH to 20, Seat.SOUTH to 20, Seat.NORTH to 11,
            Seat.EAST to 20, Seat.WEST to 20, Seat.EAST to 20, Seat.WEST to 21,
        )
        assertFalse(compute(Contract(Seat.SOUTH, ContractLevel.L80, hearts), ns81).contractMade)

        val ns82 = tricks(
            Seat.SOUTH to 30, Seat.NORTH to 20, Seat.SOUTH to 20, Seat.NORTH to 12,
            Seat.EAST to 20, Seat.WEST to 20, Seat.EAST to 20, Seat.WEST to 20,
        )
        assertTrue(compute(Contract(Seat.SOUTH, ContractLevel.L80, hearts), ns82).contractMade)
    }

    @Test
    fun `mode annonce seule`() {
        val rules = GameRules(scoringMode = ScoringMode.ANNOUNCED_ONLY)
        val r = compute(Contract(Seat.SOUTH, ContractLevel.L100, hearts, CoincheLevel.COINCHED), ns110, rules = rules)
        assertEquals(200, r.awardedPoints[Team.NORTH_SOUTH])
        assertEquals(0, r.awardedPoints[Team.EAST_WEST])
    }
}
