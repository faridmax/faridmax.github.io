package com.coinche.domain.model

import kotlinx.serialization.Serializable

/** Paire de scores Nord-Sud / Est-Ouest, immuable. */
@Serializable
data class TeamScores(
    val northSouth: Int = 0,
    val eastWest: Int = 0,
) {
    operator fun get(team: Team): Int = when (team) {
        Team.NORTH_SOUTH -> northSouth
        Team.EAST_WEST -> eastWest
    }

    fun add(team: Team, points: Int): TeamScores = when (team) {
        Team.NORTH_SOUTH -> copy(northSouth = northSouth + points)
        Team.EAST_WEST -> copy(eastWest = eastWest + points)
    }

    operator fun plus(other: TeamScores): TeamScores =
        TeamScores(northSouth + other.northSouth, eastWest + other.eastWest)

    companion object {
        val ZERO = TeamScores()
    }
}

/** Bilan d'une donne, produit par le ScoreCalculator. */
@Serializable
data class RoundResult(
    val contract: Contract,
    /** Points de cartes réalisés, dix de der inclus (total 162, ou 250 pour l'équipe capot). */
    val cardPoints: TeamScores,
    /** Points d'annonces retenus (hors Belote) : seule l'équipe à la meilleure annonce marque. */
    val announcementPoints: TeamScores,
    /** Belote-Rebelote (imprenable). Plusieurs possibles en Tout Atout. */
    val belotePoints: TeamScores,
    val tricksWon: TeamScores,
    /** Équipe ayant remporté les 8 plis, s'il y en a une. */
    val capotTeam: Team?,
    val contractMade: Boolean,
    /** Points finalement marqués sur la feuille pour cette donne. */
    val awardedPoints: TeamScores,
)
