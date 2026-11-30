package com.coinche.domain.model

import com.coinche.domain.rules.CardValues
import kotlinx.serialization.Serializable

@Serializable
data class PlayedCard(
    val seat: Seat,
    val card: Card,
)

/**
 * Un pli en cours ou terminé. Immuable : [play] renvoie un nouveau pli.
 */
@Serializable
data class Trick(
    val leader: Seat,
    val plays: List<PlayedCard> = emptyList(),
) {
    init {
        require(plays.size <= SIZE) { "Un pli contient au plus $SIZE cartes" }
    }

    val isEmpty: Boolean get() = plays.isEmpty()
    val isComplete: Boolean get() = plays.size == SIZE

    /** Couleur demandée (celle de la première carte), null si le pli est vide. */
    val ledSuit: Suit? get() = plays.firstOrNull()?.card?.suit

    /** Joueur qui doit jouer maintenant, null si le pli est complet. */
    val nextSeat: Seat? get() = if (isComplete) null else leader.next(plays.size)

    val cards: List<Card> get() = plays.map { it.card }

    fun play(seat: Seat, card: Card): Trick {
        check(!isComplete) { "Le pli est déjà complet" }
        require(seat == nextSeat) { "Ce n'est pas à ${seat.label} de jouer (attendu : ${nextSeat?.label})" }
        return copy(plays = plays + PlayedCard(seat, card))
    }

    /** Carte actuellement maîtresse du pli (null si vide). */
    fun currentWinner(trumpMode: TrumpMode): PlayedCard? = CardValues.winningPlay(plays, trumpMode)

    /** Points des cartes du pli (hors dix de der). */
    fun points(trumpMode: TrumpMode): Int = CardValues.sumPoints(cards, trumpMode)

    companion object {
        const val SIZE = 4
    }
}

/** Pli terminé, figé avec son vainqueur et sa valeur. */
@Serializable
data class CompletedTrick(
    val trick: Trick,
    val winner: Seat,
    /** Points des cartes, dix de der inclus si c'est le dernier pli. */
    val points: Int,
    val isLast: Boolean,
)
