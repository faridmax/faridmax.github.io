package com.coinche.domain.model

import kotlinx.serialization.Serializable

/**
 * Paliers d'enchère : 80 à 180 par pas de 10, puis Capot (250) et Générale (500).
 * L'ordre de déclaration EST l'ordre croissant des enchères.
 */
enum class ContractLevel(val points: Int, val label: String) {
    L80(80, "80"),
    L90(90, "90"),
    L100(100, "100"),
    L110(110, "110"),
    L120(120, "120"),
    L130(130, "130"),
    L140(140, "140"),
    L150(150, "150"),
    L160(160, "160"),
    L170(170, "170"),
    L180(180, "180"),

    /** L'équipe preneuse doit remporter les 8 plis. */
    CAPOT(250, "Capot"),

    /** Le preneur doit remporter SEUL les 8 plis. */
    GENERALE(500, "Générale");

    /** Palier immédiatement supérieur, ou null si on est déjà à Générale. */
    fun next(): ContractLevel? = entries.getOrNull(ordinal + 1)

    /** Tous les paliers strictement supérieurs à celui-ci. */
    fun higherLevels(): List<ContractLevel> = entries.drop(ordinal + 1)

    companion object {
        val MIN: ContractLevel = L80

        fun fromPoints(points: Int): ContractLevel? = entries.firstOrNull { it.points == points }
    }
}

/** Action possible d'un joueur pendant les enchères. */
@Serializable
sealed interface BidAction {
    val label: String

    @Serializable
    data object Pass : BidAction {
        override val label: String = "Passe"
    }

    /** Annonce d'un contrat : palier + couleur (ou SA / TA). */
    @Serializable
    data class Take(val level: ContractLevel, val trumpMode: TrumpMode) : BidAction {
        override val label: String get() = "${level.label} ${trumpMode.label}"
    }

    /** Contre de la défense sur le dernier contrat adverse : points x2. */
    @Serializable
    data object Coinche : BidAction {
        override val label: String = "Coinche"
    }

    /** Réponse de l'équipe preneuse à une coinche : points x4. */
    @Serializable
    data object Surcoinche : BidAction {
        override val label: String = "Surcoinche"
    }
}

/** Une enchère prononcée par un joueur. */
@Serializable
data class Bid(
    val seat: Seat,
    val action: BidAction,
) {
    override fun toString(): String = "${seat.label} : ${action.label}"
}
