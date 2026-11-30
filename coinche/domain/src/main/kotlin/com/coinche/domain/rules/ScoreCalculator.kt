package com.coinche.domain.rules

import com.coinche.domain.model.Announcement
import com.coinche.domain.model.CompletedTrick
import com.coinche.domain.model.Contract
import com.coinche.domain.model.GameState
import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Team
import com.coinche.domain.model.TeamScores

/**
 * Calcul du score d'une donne terminée (voir [ScoringMode] pour les formules).
 *
 * Réussite du contrat :
 * - Générale : le preneur remporte seul les 8 plis ;
 * - Capot    : l'équipe preneuse remporte les 8 plis ;
 * - sinon    : au moins 82 points de plis (hors annonces, dix de der compris, sur 162) ET
 *              points de cartes + annonces retenues + Belote de l'équipe preneuse ≥ valeur du contrat.
 * Une équipe capot compte 250 points de cartes au lieu de 162.
 */
object ScoreCalculator {

    const val CAPOT_CARD_POINTS = 250
    const val FULL_ROUND_POINTS = 160

    /** Minimum de points de plis (hors annonces) que le preneur doit réaliser, quel que soit son contrat. */
    const val MIN_CARD_POINTS = 82

    fun compute(
        contract: Contract,
        tricks: List<CompletedTrick>,
        announcements: List<Announcement>,
        rules: GameRules,
        firstSeat: Seat,
    ): RoundResult {
        require(tricks.size == GameState.TRICKS_PER_ROUND) { "Une donne compte ${GameState.TRICKS_PER_ROUND} plis" }
        val taker = contract.takerTeam
        val defender = contract.defenderTeam
        val zero = TeamScores.ZERO

        val tricksWon = tricks.fold(zero) { acc, t -> acc.add(t.winner.team, 1) }
        val capotTeam = Team.entries.firstOrNull { tricksWon[it] == GameState.TRICKS_PER_ROUND }
        val cardPoints = if (capotTeam != null) {
            zero.add(capotTeam, CAPOT_CARD_POINTS)
        } else {
            tricks.fold(zero) { acc, t -> acc.add(t.winner.team, t.points) }
        }

        // Seules comptent la Belote et les annonces déclarées au premier pli.
        val counted = announcements.filter { it.counts }
        val belotePoints = counted
            .filter { it.type.isBelote }
            .fold(zero) { acc, a -> acc.add(a.team, a.points) }

        val announcementTeam = AnnouncementDetector.winningTeam(counted, contract.trumpMode, firstSeat)
        val announcementPoints = if (announcementTeam == null) zero else zero.add(
            announcementTeam,
            counted.filter { !it.type.isBelote && it.team == announcementTeam }.sumOf { it.points },
        )

        val contractMade = when {
            contract.isGenerale -> tricks.all { it.winner == contract.taker }
            contract.isCapot -> capotTeam == taker
            else -> cardPoints[taker] >= MIN_CARD_POINTS &&
                cardPoints[taker] + announcementPoints[taker] + belotePoints[taker] >= contract.points
        }

        val value = contract.points * contract.multiplier
        val allAnnouncements = announcementPoints[taker] + announcementPoints[defender]

        val awarded = when (rules.scoringMode) {
            ScoringMode.POINTS_PLUS_CONTRACT -> when {
                contractMade && !contract.isCoinched -> zero
                    .add(taker, cardPoints[taker] + announcementPoints[taker] + value)
                    .add(defender, cardPoints[defender] + announcementPoints[defender])
                contractMade -> zero
                    .add(taker, maxOf(FULL_ROUND_POINTS, cardPoints[taker]) + value + allAnnouncements)
                else -> zero
                    .add(defender, maxOf(FULL_ROUND_POINTS, cardPoints[defender]) + value + allAnnouncements)
            }
            ScoringMode.ANNOUNCED_ONLY ->
                if (contractMade) {
                    zero.add(taker, value + announcementPoints[taker]).add(defender, announcementPoints[defender])
                } else {
                    zero.add(defender, value + allAnnouncements)
                }
        }

        return RoundResult(
            contract = contract,
            cardPoints = cardPoints,
            announcementPoints = announcementPoints,
            belotePoints = belotePoints,
            tricksWon = tricksWon,
            capotTeam = capotTeam,
            contractMade = contractMade,
            awardedPoints = awarded + belotePoints,
        )
    }

    /** Équipe gagnante de la partie si une équipe atteint [target] (la plus haute si les deux). */
    fun gameWinner(scores: TeamScores, target: Int): Team? {
        val reached = Team.entries.filter { scores[it] >= target }
        return when (reached.size) {
            0 -> null
            1 -> reached.single()
            else -> when {
                scores.northSouth > scores.eastWest -> Team.NORTH_SOUTH
                scores.eastWest > scores.northSouth -> Team.EAST_WEST
                else -> null // égalité parfaite : on joue une donne de plus
            }
        }
    }
}
