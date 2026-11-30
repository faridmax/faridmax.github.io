package com.coinche.domain.model

import kotlinx.serialization.Serializable

/** Une carte, immuable. L'égalité structurelle (data class) suffit : il n'y a qu'un exemplaire de chaque carte. */
@Serializable
data class Card(
    val suit: Suit,
    val rank: Rank,
) {
    override fun toString(): String = "${rank.label}${suit.symbol}"

    companion object {
        /** Les 32 cartes, triées par couleur puis par ordre naturel. */
        val FULL_DECK: List<Card> = Suit.entries.flatMap { suit ->
            Rank.entries.map { rank -> Card(suit, rank) }
        }

        const val DECK_SIZE = 32
        const val HAND_SIZE = 8
    }
}
