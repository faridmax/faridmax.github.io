package com.coinche.domain.rules

import com.coinche.domain.model.Card
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Trick
import com.coinche.domain.model.TrumpMode

/**
 * Cartes jouables selon les règles françaises.
 *
 * Contrat à la couleur :
 *  1. Atout demandé → monter sur le plus fort atout du pli si possible, sinon un atout quelconque, sinon n'importe quoi.
 *  2. Couleur demandée possédée → la fournir (n'importe quelle carte de la couleur).
 *  3. Pas de la couleur :
 *     - partenaire maître (si [GameRules.partnerMasterFreesPlayer]) → libre ;
 *     - sinon couper, en surcoupant si possible ; sans atout plus fort, sous-couper ; sans atout, défausse libre.
 * Sans Atout : fournir si possible, sinon défausse libre.
 * Tout Atout : fournir en montant si possible (chaque couleur est un atout), sinon défausse libre.
 */
object PlayRules {

    fun legalCards(
        hand: List<Card>,
        trick: Trick,
        trumpMode: TrumpMode,
        rules: GameRules = GameRules(),
    ): List<Card> {
        val led = trick.ledSuit ?: return hand
        val follow = hand.filter { it.suit == led }
        return when (trumpMode) {
            TrumpMode.NoTrump -> follow.ifEmpty { hand }
            TrumpMode.AllTrump ->
                if (follow.isEmpty()) hand else higherOrAll(follow, trick, led, trumpMode)
            is TrumpMode.Trump -> legalWithTrump(hand, follow, trick, led, trumpMode, rules)
        }
    }

    fun isLegal(card: Card, hand: List<Card>, trick: Trick, trumpMode: TrumpMode, rules: GameRules = GameRules()): Boolean =
        card in legalCards(hand, trick, trumpMode, rules)

    private fun legalWithTrump(
        hand: List<Card>,
        follow: List<Card>,
        trick: Trick,
        led: Suit,
        mode: TrumpMode.Trump,
        rules: GameRules,
    ): List<Card> {
        val trumps = hand.filter { it.suit == mode.suit }

        if (led == mode.suit) {
            return if (trumps.isEmpty()) hand else higherOrAll(trumps, trick, mode.suit, mode)
        }
        if (follow.isNotEmpty()) return follow
        if (trumps.isEmpty()) return hand

        val seat = checkNotNull(trick.nextSeat) { "Le pli est complet" }
        val master = checkNotNull(trick.currentWinner(mode)) { "Pli vide" }
        if (rules.partnerMasterFreesPlayer && master.seat.isPartnerOf(seat)) return hand

        return higherOrAll(trumps, trick, mode.suit, mode)
    }

    /**
     * Parmi [candidates] (toutes de la couleur [suit]), celles qui battent la meilleure carte de [suit]
     * déjà posée dans le pli ; s'il n'y en a aucune, toutes les [candidates].
     */
    private fun higherOrAll(candidates: List<Card>, trick: Trick, suit: Suit, mode: TrumpMode): List<Card> {
        val best = trick.cards.filter { it.suit == suit }.maxOfOrNull { it.rankStrength(mode) }
            ?: return candidates
        return candidates.filter { it.rankStrength(mode) > best }.ifEmpty { candidates }
    }
}
