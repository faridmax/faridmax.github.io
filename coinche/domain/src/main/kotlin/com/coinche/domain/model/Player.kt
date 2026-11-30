package com.coinche.domain.model

import kotlinx.serialization.Serializable

/** Les deux équipes. Sud (humain) joue avec Nord. */
enum class Team(val label: String) {
    NORTH_SOUTH("Nord-Sud"),
    EAST_WEST("Est-Ouest");

    val opponent: Team
        get() = if (this == NORTH_SOUTH) EAST_WEST else NORTH_SOUTH
}

/**
 * Places autour de la table, déclarées dans l'ordre de jeu (distribution, enchères, cartes).
 * Vu de l'écran, le jeu passe de gauche à droite par le haut :
 * Sud (bas) → Ouest (gauche) → Nord (haut) → Est (droite).
 */
enum class Seat(val label: String) {
    SOUTH("Sud"),
    WEST("Ouest"),
    NORTH("Nord"),
    EAST("Est");

    val team: Team
        get() = if (this == SOUTH || this == NORTH) Team.NORTH_SOUTH else Team.EAST_WEST

    val partner: Seat
        get() = next(2)

    /** Le joueur situé [steps] places plus loin dans l'ordre de jeu. */
    fun next(steps: Int = 1): Seat = entries[Math.floorMod(ordinal + steps, entries.size)]

    fun isPartnerOf(other: Seat): Boolean = this != other && team == other.team

    fun isOpponentOf(other: Seat): Boolean = team != other.team
}

/**
 * - [HUMAN] : le joueur de cet appareil (ou, côté arbitre en ligne, tout humain) ;
 * - [BOT] : piloté par l'IA ;
 * - [REMOTE] : humain distant, vu depuis un client du mode en ligne (sa main est masquée).
 */
enum class PlayerType { HUMAN, BOT, REMOTE }

/**
 * Un joueur et sa main. Immuable : toute modification renvoie une copie.
 */
@Serializable
data class Player(
    val seat: Seat,
    val name: String,
    val type: PlayerType,
    val hand: List<Card> = emptyList(),
) {
    val team: Team get() = seat.team
    val isHuman: Boolean get() = type == PlayerType.HUMAN

    fun hasSuit(suit: Suit): Boolean = hand.any { it.suit == suit }

    fun cardsOf(suit: Suit): List<Card> = hand.filter { it.suit == suit }

    fun withHand(cards: List<Card>): Player = copy(hand = cards)

    fun removeCard(card: Card): Player {
        require(card in hand) { "$card n'est pas dans la main de ${seat.label}" }
        return copy(hand = hand - card)
    }
}
