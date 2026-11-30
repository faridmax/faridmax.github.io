package com.coinche.domain.model

/** Les quatre couleurs d'un jeu de 32 cartes. */
enum class Suit(
    val symbol: String,
    val frenchName: String,
    val isRed: Boolean,
) {
    HEARTS("♥", "Cœur", isRed = true),
    DIAMONDS("♦", "Carreau", isRed = true),
    SPADES("♠", "Pique", isRed = false),
    CLUBS("♣", "Trèfle", isRed = false);

    override fun toString(): String = symbol
}
