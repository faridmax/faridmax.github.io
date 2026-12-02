package com.coinche.domain.stats

import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Seat

/**
 * Statistiques cumulées du joueur humain. Les mises à jour sont des fonctions pures,
 * la persistance est assurée par un [StatsRepository].
 */
data class PlayerStats(
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val roundsPlayed: Int = 0,
    /** Contrats pris par le joueur lui-même. */
    val myContracts: Int = 0,
    val myContractsMade: Int = 0,
    /** Contrats pris par l'équipe (joueur ou partenaire). */
    val teamContracts: Int = 0,
    val teamContractsMade: Int = 0,
    /** Contrats adverses que l'équipe a fait chuter. */
    val opponentContractsSet: Int = 0,
    val coinchesByTeam: Int = 0,
    val capotsByTeam: Int = 0,
    val totalPointsScored: Int = 0,
    val bestRoundScore: Int = 0,
) {
    /** Étoiles de mérite : une au départ, puis une toutes les [WINS_PER_STAR] parties gagnées. */
    val stars: Int get() = 1 + gamesWon / WINS_PER_STAR
    val winsToNextStar: Int get() = WINS_PER_STAR - gamesWon % WINS_PER_STAR

    val winRate: Double get() = ratio(gamesWon, gamesPlayed)
    val myContractRate: Double get() = ratio(myContractsMade, myContracts)
    val teamContractRate: Double get() = ratio(teamContractsMade, teamContracts)

    /** Intègre le résultat d'une donne, vue depuis la place [humanSeat]. */
    fun withRound(result: RoundResult, humanSeat: Seat = Seat.SOUTH): PlayerStats {
        val team = humanSeat.team
        val contract = result.contract
        val ours = contract.takerTeam == team
        val scored = result.awardedPoints[team]
        return copy(
            roundsPlayed = roundsPlayed + 1,
            myContracts = myContracts + if (contract.taker == humanSeat) 1 else 0,
            myContractsMade = myContractsMade + if (contract.taker == humanSeat && result.contractMade) 1 else 0,
            teamContracts = teamContracts + if (ours) 1 else 0,
            teamContractsMade = teamContractsMade + if (ours && result.contractMade) 1 else 0,
            opponentContractsSet = opponentContractsSet + if (!ours && !result.contractMade) 1 else 0,
            coinchesByTeam = coinchesByTeam + if (!ours && contract.isCoinched) 1 else 0,
            capotsByTeam = capotsByTeam + if (result.capotTeam == team) 1 else 0,
            totalPointsScored = totalPointsScored + scored,
            bestRoundScore = maxOf(bestRoundScore, scored),
        )
    }

    fun withGame(won: Boolean): PlayerStats = copy(
        gamesPlayed = gamesPlayed + 1,
        gamesWon = gamesWon + if (won) 1 else 0,
    )

    private fun ratio(part: Int, total: Int): Double = if (total == 0) 0.0 else part.toDouble() / total

    companion object {
        const val WINS_PER_STAR = 10
    }
}
