package com.coinche.domain.ai

import com.coinche.domain.engine.PlayerView
import com.coinche.domain.model.Card
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.rules.CardValues
import com.coinche.domain.rules.rankStrength

/**
 * Mémoire d'un bot, reconstruite à chaque coup à partir de sa [PlayerView] (donc sans triche) :
 * - cartes jouées / cartes encore inconnues ;
 * - coupes connues (un joueur qui n'a pas fourni n'a plus la couleur) ;
 * - absence d'atout déduite (pas fourni, pas coupé alors qu'il y était obligé) ;
 * - couleurs entamées et défausses de chaque joueur (signalisation entre partenaires).
 */
class CardMemory(
    val me: Seat,
    val hand: List<Card>,
    val trumpMode: TrumpMode,
    val played: Set<Card>,
    private val voids: Map<Seat, Set<Suit>>,
    val suitsLedBy: Map<Seat, List<Suit>>,
    val discardsBy: Map<Seat, List<Card>>,
) {
    val trumpSuit: Suit? get() = (trumpMode as? TrumpMode.Trump)?.suit

    /** Cartes ni dans ma main ni déjà jouées : elles sont chez les trois autres joueurs. */
    val unseen: Set<Card> = Card.FULL_DECK.toSet() - hand.toSet() - played

    val opponents: List<Seat> = Seat.entries.filter { it.isOpponentOf(me) }

    fun unseenIn(suit: Suit): List<Card> = unseen.filter { it.suit == suit }

    fun isVoid(seat: Seat, suit: Suit): Boolean = suit in voids[seat].orEmpty()

    /** Coupe connue, ou couleur presque épuisée (au plus une carte dehors). */
    fun probablyVoid(seat: Seat, suit: Suit): Boolean = isVoid(seat, suit) || unseenIn(suit).size <= 1

    /** La carte est-elle la plus forte restant en jeu dans sa couleur ? */
    fun isMaster(card: Card): Boolean =
        unseen.none { it.suit == card.suit && it.rankStrength(trumpMode) > card.rankStrength(trumpMode) }

    fun mayHaveTrump(seat: Seat): Boolean {
        val trump = trumpSuit ?: return false
        return !isVoid(seat, trump) && unseenIn(trump).isNotEmpty()
    }

    /** [seat] risque-t-il de couper une entame dans [suit] ? */
    fun canCut(seat: Seat, suit: Suit): Boolean =
        trumpSuit != null && suit != trumpSuit && probablyVoid(seat, suit) && mayHaveTrump(seat)

    companion object {
        fun from(view: PlayerView): CardMemory {
            val mode = checkNotNull(view.contract) { "Pas de contrat" }.trumpMode
            val trumpSuit = (mode as? TrumpMode.Trump)?.suit
            val voids = Seat.entries.associateWith { mutableSetOf<Suit>() }
            val led = Seat.entries.associateWith { mutableListOf<Suit>() }
            val discards = Seat.entries.associateWith { mutableListOf<Card>() }

            val tricks = view.completedTricks.map { it.trick } + listOfNotNull(view.currentTrick)
            for (trick in tricks) {
                val plays = trick.plays
                val ledSuit = plays.firstOrNull()?.card?.suit ?: continue
                led.getValue(plays.first().seat) += ledSuit

                for (i in 1 until plays.size) {
                    val play = plays[i]
                    if (play.card.suit == ledSuit) continue
                    voids.getValue(play.seat) += ledSuit

                    if (trumpSuit != null && play.card.suit == trumpSuit) continue // il a coupé
                    discards.getValue(play.seat) += play.card
                    if (trumpSuit != null) {
                        // Ni fourni ni coupé : plus d'atout… sauf si son partenaire était maître (liberté de jeu).
                        val master = checkNotNull(CardValues.winningPlay(plays.subList(0, i), mode))
                        val wasFree = view.rules.partnerMasterFreesPlayer && master.seat.isPartnerOf(play.seat)
                        if (!wasFree) voids.getValue(play.seat) += trumpSuit
                    }
                }
            }
            return CardMemory(view.seat, view.hand, mode, view.playedCards.toSet(), voids, led, discards)
        }
    }
}
