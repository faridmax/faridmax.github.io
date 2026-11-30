package com.coinche.domain.model

import kotlinx.serialization.Serializable

enum class CoincheLevel(val multiplier: Int, val label: String) {
    NONE(1, ""),
    COINCHED(2, "Coinché"),
    SURCOINCHED(4, "Surcoinché"),
}

/**
 * Contrat final issu des enchères.
 */
@Serializable
data class Contract(
    val taker: Seat,
    val level: ContractLevel,
    val trumpMode: TrumpMode,
    val coincheLevel: CoincheLevel = CoincheLevel.NONE,
) {
    val takerTeam: Team get() = taker.team
    val defenderTeam: Team get() = takerTeam.opponent

    /** Valeur annoncée (80..180, 250, 500). */
    val points: Int get() = level.points
    val multiplier: Int get() = coincheLevel.multiplier

    val isCapot: Boolean get() = level == ContractLevel.CAPOT
    val isGenerale: Boolean get() = level == ContractLevel.GENERALE
    val isCoinched: Boolean get() = coincheLevel != CoincheLevel.NONE

    /** Couleur d'atout, ou null en SA / TA. */
    val trumpSuit: Suit? get() = (trumpMode as? TrumpMode.Trump)?.suit

    fun coinched(): Contract = copy(coincheLevel = CoincheLevel.COINCHED)

    fun surcoinched(): Contract {
        check(coincheLevel == CoincheLevel.COINCHED) { "On ne peut surcoincher qu'un contrat coinché" }
        return copy(coincheLevel = CoincheLevel.SURCOINCHED)
    }

    override fun toString(): String =
        listOf(level.label, trumpMode.label, coincheLevel.label, "(${taker.label})")
            .filter { it.isNotEmpty() }
            .joinToString(" ")
}
