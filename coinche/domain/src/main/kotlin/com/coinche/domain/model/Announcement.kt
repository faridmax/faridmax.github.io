package com.coinche.domain.model

import kotlinx.serialization.Serializable

/**
 * Types d'annonces (barème officiel) :
 *
 * - Carré de Valets 200, Carré de 9 150, Carré de Rois / Dames / As / 10 : 100 (pas de carré de 7 ni de 8) ;
 * - Suite de 5 cartes ou plus (Cent) 100, de 4 (Cinquante) 50, de 3 (Tierce) 20,
 *   dans l'ordre naturel 7-8-9-10-V-D-R-A et dans une même couleur ;
 * - Belote/Rebelote : Roi + Dame d'atout, 20 points imprenables (toujours acquis à l'équipe qui les détient).
 */
enum class AnnouncementType(val points: Int, val label: String) {
    BELOTE(20, "Belote-Rebelote"),
    TIERCE(20, "Tierce"),
    CINQUANTE(50, "Cinquante"),
    CENT(100, "Cent"),
    CARRE(100, "Carré"),            // As, 10, Roi, Dame
    CARRE_NINES(150, "Carré de 9"),
    CARRE_JACKS(200, "Carré de Valets");

    val isBelote: Boolean get() = this == BELOTE
    val isSequence: Boolean get() = this == TIERCE || this == CINQUANTE || this == CENT
    val isSquare: Boolean get() = this == CARRE || this == CARRE_NINES || this == CARRE_JACKS
}

/**
 * Une annonce détectée dans une main. Elle ne compte que si elle a été [declared] pendant le premier pli
 * (la Belote, elle, compte toujours dès que le Roi et la Dame d'atout sont joués).
 */
@Serializable
data class Announcement(
    val seat: Seat,
    val type: AnnouncementType,
    val cards: List<Card>,
    val declared: Boolean = false,
) {
    val team: Team get() = seat.team
    val points: Int get() = type.points

    /** Compte dans le calcul des points : Belote (toujours) ou annonce déclarée. */
    val counts: Boolean get() = type.isBelote || declared

    /** « Tierce ♥ », « Cinquante ♠ », « Carré d'As », « Carré de Valets »… */
    val displayLabel: String
        get() = when {
            type.isSequence -> "${type.label} ${cards.first().suit.symbol}"
            type == AnnouncementType.CARRE -> when (cards.first().rank) {
                Rank.ACE -> "Carré d'As"
                Rank.KING -> "Carré de Rois"
                Rank.QUEEN -> "Carré de Dames"
                else -> "Carré de 10"
            }
            else -> type.label
        }

    override fun toString(): String = "${type.label} (${seat.label}) ${cards.joinToString(" ")}"
}
