package com.coinche.domain.ai

import com.coinche.domain.engine.PlayerView
import com.coinche.domain.model.Card
import com.coinche.domain.model.Contract
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Trick
import com.coinche.domain.rules.CardValues
import com.coinche.domain.rules.points
import com.coinche.domain.rules.rankStrength

/**
 * Jeu de la carte. Le bot choisit TOUJOURS parmi `view.legalCards`.
 *
 * Entame :
 *  1. Camp preneur à la couleur : faire tomber les atouts (atout maître, ou petit atout si le preneur en a 3+).
 *  2. Encaisser une carte maîtresse qui ne risque pas d'être coupée (As d'abord).
 *  3. Rejouer la couleur entamée par le partenaire.
 *  4. Sinon la carte la moins coûteuse, en évitant l'atout, les couleurs où un adversaire coupe,
 *     celles que le partenaire a défaussées, et les 10 / As secs.
 *
 * En cours de pli :
 *  - partenaire maître et pli sûr → charger (donner le plus de points sans brûler une maîtresse ni un atout) ;
 *  - adversaire maître → prendre avec la carte gagnante la moins coûteuse si elle est sûre,
 *    ou si l'on est 3e / dernier / si le pli vaut au moins 10 points ; sinon se défausser au plus bas.
 */
object PlayingBot {

    fun choose(view: PlayerView): Card {
        val legal = view.legalCards
        require(legal.isNotEmpty()) { "Aucune carte jouable pour ${view.seat.label}" }
        if (legal.size == 1) return legal.single()
        val ctx = Ctx(
            view = view,
            contract = checkNotNull(view.contract),
            trick = checkNotNull(view.currentTrick),
            legal = legal,
            memory = CardMemory.from(view),
        )
        return if (ctx.trick.isEmpty) lead(ctx) else follow(ctx)
    }

    private class Ctx(
        val view: PlayerView,
        val contract: Contract,
        val trick: Trick,
        val legal: List<Card>,
        val memory: CardMemory,
    ) {
        val me: Seat = view.seat
        val mode = contract.trumpMode
        val trumpSuit: Suit? = contract.trumpSuit
        val isTakerTeam: Boolean = contract.takerTeam == me.team

        /** Joueurs qui joueront après moi dans ce pli. */
        val playersAfterMe: List<Seat> = (1..(Trick.SIZE - 1 - trick.plays.size)).map { me.next(it) }

        fun isTrump(card: Card) = card.suit == trumpSuit
        fun points(card: Card) = card.points(mode)
        fun strength(card: Card) = card.rankStrength(mode)

        /** Valeur à conserver : plus elle est haute, moins on a envie de jouer la carte. */
        fun keepValue(card: Card): Int {
            var value = points(card) * 3 + strength(card)
            if (isTrump(card)) value += 40
            if (memory.isMaster(card)) value += 25
            return value
        }
    }

    // ------------------------------------------------------------------------------------ Entame

    private fun lead(c: Ctx): Card {
        val m = c.memory
        val hand = c.legal

        // 1. Faire tomber les atouts
        if (c.trumpSuit != null && c.isTakerTeam) {
            val myTrumps = hand.filter(c::isTrump)
            val opponentsHaveTrumps = m.opponents.any { m.mayHaveTrump(it) }
            if (myTrumps.isNotEmpty() && opponentsHaveTrumps) {
                myTrumps.filter(m::isMaster).maxByOrNull(c::strength)?.let { return it }
                if (c.me == c.contract.taker && myTrumps.size >= 3) return myTrumps.minBy(c::strength)
            }
        }

        // 2. Encaisser une maîtresse non coupable
        hand.filter { !c.isTrump(it) && m.isMaster(it) && m.opponents.none { o -> m.canCut(o, it.suit) } }
            .maxByOrNull(c::points)
            ?.let { return it }

        // 3. Rejouer la couleur du partenaire (la plus récente d'abord)
        m.suitsLedBy[c.me.partner].orEmpty()
            .filter { it != c.trumpSuit }
            .asReversed()
            .firstNotNullOfOrNull { suit -> hand.filter { it.suit == suit }.minByOrNull(c::strength) }
            ?.let { return it }

        // 4. Entame la moins coûteuse
        return hand.minBy { leadCost(c, it) }
    }

    private fun leadCost(c: Ctx, card: Card): Int {
        val m = c.memory
        var cost = c.points(card) * 3 + c.strength(card)
        if (c.isTrump(card)) cost += 60
        if (m.opponents.any { m.canCut(it, card.suit) }) cost += 25
        if (m.discardsBy[c.me.partner].orEmpty().any { it.suit == card.suit }) cost += 10
        if (c.legal.count { it.suit == card.suit } == 1 && c.points(card) >= 10) cost += 20 // 10 ou As sec
        return cost
    }

    // ------------------------------------------------------------------------------------ Fournir

    private fun follow(c: Ctx): Card {
        val led = checkNotNull(c.trick.ledSuit)
        val winner = checkNotNull(c.trick.currentWinner(c.mode))
        val isLast = c.playersAfterMe.isEmpty()
        val beating = c.legal.filter { CardValues.beats(it, winner.card, c.mode, led) }

        if (winner.seat == c.me.partner) {
            if (isLast || holds(c, winner.card, led)) return charge(c, led)
            // Partenaire menacé : reprendre avec une carte sûre si possible.
            beating.filter { holds(c, it, led) }.maxByOrNull(c::points)?.let { return it }
            return discard(c)
        }

        if (beating.isEmpty()) return discard(c)
        if (isLast) return beating.minBy(c::keepValue)

        beating.filter { holds(c, it, led) }.minByOrNull(c::keepValue)?.let { return it }

        val trickPoints = c.trick.points(c.mode)
        val iAmThird = c.trick.plays.size == 2
        return if (iAmThird || trickPoints >= 10) beating.minBy(c::keepValue) else discard(c)
    }

    /** Si [card] est maîtresse du pli, le restera-t-elle face aux adversaires qui jouent après moi ? */
    private fun holds(c: Ctx, card: Card, led: Suit): Boolean =
        c.playersAfterMe
            .filter { it.isOpponentOf(c.me) }
            .none { opponent -> canBeat(c, opponent, card, led) }

    private fun canBeat(c: Ctx, opponent: Seat, card: Card, led: Suit): Boolean {
        val m = c.memory
        return m.unseen
            .filter { CardValues.beats(it, card, c.mode, led) }
            .any { stronger ->
                when {
                    stronger.suit == led -> !m.isVoid(opponent, led)
                    c.isTrump(stronger) -> !m.isVoid(opponent, stronger.suit) && m.probablyVoid(opponent, led)
                    else -> false
                }
            }
    }

    /** Le partenaire gagne : donner des points sans sacrifier d'atout ni de maîtresse d'une autre couleur. */
    private fun charge(c: Ctx, led: Suit): Card {
        val m = c.memory
        val nonTrump = c.legal.filterNot(c::isTrump)
        if (nonTrump.isEmpty()) return discard(c)
        val candidates = nonTrump.filterNot { it.suit != led && m.isMaster(it) }.ifEmpty { nonTrump }
        return candidates.maxWith(compareBy<Card>({ c.points(it) }, { -c.strength(it) }))
    }

    private fun discard(c: Ctx): Card = c.legal.minBy(c::keepValue)
}
