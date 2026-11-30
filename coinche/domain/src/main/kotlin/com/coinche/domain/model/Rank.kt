package com.coinche.domain.model

/**
 * Hauteurs d'un jeu de 32 cartes.
 *
 * L'ordre de déclaration est l'ordre « naturel » 7-8-9-10-V-D-R-A, utilisé
 * UNIQUEMENT pour détecter les séquences d'annonces (tierce, cinquante, cent).
 * La force au jeu et les points dépendent du contrat : voir [com.coinche.domain.rules.CardValues].
 */
enum class Rank(
    val label: String,
    val frenchName: String,
) {
    SEVEN("7", "Sept"),
    EIGHT("8", "Huit"),
    NINE("9", "Neuf"),
    TEN("10", "Dix"),
    JACK("V", "Valet"),
    QUEEN("D", "Dame"),
    KING("R", "Roi"),
    ACE("A", "As");

    /** Position dans l'ordre naturel des séquences (0 = 7, 7 = As). */
    val sequenceOrder: Int get() = ordinal

    override fun toString(): String = label
}
