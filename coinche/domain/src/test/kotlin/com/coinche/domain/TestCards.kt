package com.coinche.domain

import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Trick

/** Notation courte pour les tests : "A♠", "10♥", "V♦", "D♣", "R♠", "9♥"… */
fun card(notation: String): Card {
    val suit = Suit.entries.first { it.symbol == notation.takeLast(1) }
    val rank = Rank.entries.first { it.label == notation.dropLast(1) }
    return Card(suit, rank)
}

fun cards(vararg notations: String): List<Card> = notations.map(::card)

/** Pli dont [leader] entame, les cartes étant posées dans l'ordre de jeu. */
fun trickOf(leader: Seat, vararg notations: String): Trick =
    notations.foldIndexed(Trick(leader)) { i, trick, n -> trick.play(leader.next(i), card(n)) }
