package com.coinche.domain.model

import kotlinx.serialization.Serializable

/**
 * « Couleur » d'un contrat : une couleur d'atout, Sans Atout ou Tout Atout.
 */
@Serializable
sealed interface TrumpMode {
    val label: String

    /** Contrat classique : une couleur est atout. */
    @Serializable
    data class Trump(val suit: Suit) : TrumpMode {
        override val label: String get() = suit.frenchName
    }

    /** Sans Atout : aucune couleur n'est atout, on ne peut pas couper. */
    @Serializable
    data object NoTrump : TrumpMode {
        override val label: String = "Sans Atout"
    }

    /**
     * Tout Atout : chaque couleur suit l'ordre de l'atout (V, 9, A, 10, R, D, 8, 7),
     * mais seul la couleur demandée peut remporter le pli (on ne « coupe » pas).
     */
    @Serializable
    data object AllTrump : TrumpMode {
        override val label: String = "Tout Atout"
    }

    companion object {
        /** Les 6 « couleurs » d'enchère, dans l'ordre d'affichage du panneau d'enchères. */
        val ALL: List<TrumpMode> = Suit.entries.map(::Trump) + NoTrump + AllTrump
    }
}
