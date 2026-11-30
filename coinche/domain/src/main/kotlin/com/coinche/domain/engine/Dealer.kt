package com.coinche.domain.engine

import com.coinche.domain.model.Card
import com.coinche.domain.model.Seat
import kotlin.random.Random

/** Mélange et distribution. Le [Random] est injectable pour des tests reproductibles. */
class Dealer(private val random: Random = Random.Default) {

    /** Paquet mélangé puis coupé, prêt pour [GameAction.StartRound]. */
    fun newDeck(): List<Card> = cut(Card.FULL_DECK.shuffled(random))

    /** Coupe : au moins 3 cartes de chaque côté. */
    fun cut(deck: List<Card>): List<Card> {
        val at = random.nextInt(3, deck.size - 2)
        return deck.drop(at) + deck.take(at)
    }

    companion object {
        private val PACKETS = listOf(3, 2, 3)

        /** Distribution 3-2-3 en commençant par le joueur qui suit le donneur dans l'ordre de jeu. */
        fun deal(deck: List<Card>, dealer: Seat): Map<Seat, List<Card>> {
            require(deck.size == Card.DECK_SIZE) { "Le paquet doit contenir ${Card.DECK_SIZE} cartes" }
            val hands = Seat.entries.associateWith { mutableListOf<Card>() }
            var index = 0
            for (packet in PACKETS) {
                for (offset in 1..Seat.entries.size) {
                    hands.getValue(dealer.next(offset)) += deck.subList(index, index + packet)
                    index += packet
                }
            }
            return hands
        }
    }
}
