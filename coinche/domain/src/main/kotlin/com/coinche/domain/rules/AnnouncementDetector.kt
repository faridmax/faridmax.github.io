package com.coinche.domain.rules

import com.coinche.domain.model.Announcement
import com.coinche.domain.model.AnnouncementType
import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Team
import com.coinche.domain.model.TrumpMode

/**
 * Détection automatique des annonces dans une main de 8 cartes (au début du jeu de la carte).
 * Simplification assumée : une même carte peut servir à une suite et à un carré.
 */
object AnnouncementDetector {

    fun detect(seat: Seat, hand: List<Card>, trumpMode: TrumpMode, rules: GameRules = GameRules()): List<Announcement> {
        val belote = belote(seat, hand, trumpMode, rules)
        if (!rules.announcementsEnabled) return belote
        return belote + sequences(seat, hand) + squares(seat, hand)
    }

    /** Couleurs où Roi + Dame forment une Belote pour ce contrat. */
    fun beloteSuits(trumpMode: TrumpMode, rules: GameRules = GameRules()): List<Suit> = when (trumpMode) {
        is TrumpMode.Trump -> listOf(trumpMode.suit)
        TrumpMode.AllTrump -> if (rules.beloteInAllTrump) Suit.entries.toList() else emptyList()
        TrumpMode.NoTrump -> emptyList()
    }

    fun belote(seat: Seat, hand: List<Card>, trumpMode: TrumpMode, rules: GameRules = GameRules()): List<Announcement> =
        beloteSuits(trumpMode, rules)
            .map { suit -> listOf(Card(suit, Rank.KING), Card(suit, Rank.QUEEN)) }
            .filter { pair -> hand.containsAll(pair) }
            .map { pair -> Announcement(seat, AnnouncementType.BELOTE, pair) }

    /** Suites d'au moins 3 cartes de la même couleur dans l'ordre 7-8-9-10-V-D-R-A. */
    fun sequences(seat: Seat, hand: List<Card>): List<Announcement> =
        Suit.entries.flatMap { suit ->
            val cards = hand.filter { it.suit == suit }.sortedBy { it.rank.sequenceOrder }
            val runs = mutableListOf<List<Card>>()
            var run = mutableListOf<Card>()
            for (card in cards) {
                if (run.isNotEmpty() && card.rank.sequenceOrder != run.last().rank.sequenceOrder + 1) {
                    runs += run
                    run = mutableListOf()
                }
                run += card
            }
            if (run.isNotEmpty()) runs += run

            runs.mapNotNull { r ->
                val type = when {
                    r.size >= 5 -> AnnouncementType.CENT
                    r.size == 4 -> AnnouncementType.CINQUANTE
                    r.size == 3 -> AnnouncementType.TIERCE
                    else -> null
                }
                type?.let { Announcement(seat, it, r) }
            }
        }

    /** Carrés (pas de carré de 7 ni de 8). */
    fun squares(seat: Seat, hand: List<Card>): List<Announcement> =
        hand.groupBy { it.rank }
            .filter { (rank, cards) -> cards.size == 4 && rank != Rank.SEVEN && rank != Rank.EIGHT }
            .map { (rank, cards) ->
                val type = when (rank) {
                    Rank.JACK -> AnnouncementType.CARRE_JACKS
                    Rank.NINE -> AnnouncementType.CARRE_NINES
                    else -> AnnouncementType.CARRE
                }
                Announcement(seat, type, cards)
            }

    /**
     * Équipe dont les annonces (hors Belote) sont comptées : celle qui détient la meilleure annonce.
     * Départage : valeur, puis longueur, puis hauteur de la carte de tête, puis suite à l'atout,
     * puis priorité au joueur le plus proche de [firstSeat] (l'entame).
     */
    fun winningTeam(announcements: List<Announcement>, trumpMode: TrumpMode, firstSeat: Seat): Team? {
        val trumpSuit = (trumpMode as? TrumpMode.Trump)?.suit
        val comparator = compareBy<Announcement>(
            { it.points },
            { it.cards.size },
            { a -> a.cards.maxOf { it.rank.sequenceOrder } },
            { a -> if (a.type.isSequence && a.cards.first().suit == trumpSuit) 1 else 0 },
            { a -> -Math.floorMod(a.seat.ordinal - firstSeat.ordinal, Seat.entries.size) },
        )
        return announcements
            .filterNot { it.type.isBelote }
            .maxWithOrNull(comparator)
            ?.team
    }
}
