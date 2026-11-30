package com.coinche.domain.ai

import com.coinche.domain.engine.PlayerView
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.Contract
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.rules.CardValues

/**
 * Stratégie d'enchères, par ordre de priorité :
 * 1. Surcoinche si l'équipe est nettement au-dessus du contrat coinché.
 * 2. Coinche si la défense estimée fait chuter le contrat adverse avec de la marge.
 * 3. Soutien du partenaire (une seule fois par donne) : on ajoute ce que notre main lui apporte
 *    (Valet/9 d'atout, As extérieurs, Belote…), arrondi à la dizaine.
 * 4. Prise dans son meilleur mode, au palier estimé (on « annonce son jeu »), plafonné à 160 ;
 *    Capot si l'estimation est écrasante. Changer la couleur du partenaire exige +30.
 */
object BiddingBot {

    private const val SURCOINCHE_MARGIN = 30
    private const val COINCHE_MARGIN = 30
    private const val PARTNER_DEFENSE = 20
    private const val SWITCH_FROM_PARTNER_MARGIN = 30
    private const val MAX_NATURAL_BID = 160
    private const val CAPOT_THRESHOLD = 230

    fun choose(view: PlayerView): BidAction {
        val options = checkNotNull(view.bidOptions) { "Ce n'est pas au tour de ${view.seat.label} de parler" }
        val bidding = checkNotNull(view.bidding)
        val hand = view.hand
        val current = bidding.currentContract

        // 1. Surcoinche
        if (current != null && options.canSurcoinche) {
            val confidence = if (current.taker == view.seat) {
                HandEvaluator.evaluate(hand, current.trumpMode).estimatedContract
            } else {
                current.points + supportPoints(hand, current.trumpMode)
            }
            return if (confidence >= current.points + SURCOINCHE_MARGIN) BidAction.Surcoinche else BidAction.Pass
        }

        // 2. Coinche
        if (current != null && options.canCoinche && shouldCoinche(hand, current)) return BidAction.Coinche
        if (!options.canTake) return BidAction.Pass

        val candidates = mutableListOf<BidAction.Take>()
        val take = bidding.highestTake
        val partnerTake = take?.takeIf { it.seat == view.seat.partner }?.action as? BidAction.Take

        // 3. Soutien du partenaire
        if (partnerTake != null) {
            val alreadySupported = bidding.bids.any {
                it.seat == view.seat && (it.action as? BidAction.Take)?.trumpMode == partnerTake.trumpMode
            }
            if (!alreadySupported) {
                val target = partnerTake.level.points + floor10(supportPoints(hand, partnerTake.trumpMode))
                levelAtMost(minOf(target, MAX_NATURAL_BID))?.let { candidates += BidAction.Take(it, partnerTake.trumpMode) }
            }
        }

        // 4. Prise personnelle
        HandEvaluator.best(hand)?.let { best ->
            val estimate = best.estimatedContract
            val threshold = if (partnerTake != null && partnerTake.trumpMode != best.trumpMode) {
                partnerTake.level.points + SWITCH_FROM_PARTNER_MARGIN
            } else {
                0
            }
            if (estimate >= threshold) {
                val level = if (estimate >= CAPOT_THRESHOLD) ContractLevel.CAPOT else levelAtMost(minOf(estimate, MAX_NATURAL_BID))
                level?.let { candidates += BidAction.Take(it, best.trumpMode) }
            }
        }

        return candidates
            .filter { it.level in options.availableLevels }
            .maxByOrNull { it.level }
            ?: BidAction.Pass
    }

    /** Ce que ma main apporte à un partenaire qui a pris dans [mode]. */
    fun supportPoints(hand: List<Card>, mode: TrumpMode): Int {
        fun has(suit: Suit, rank: Rank) = Card(suit, rank) in hand
        return when (mode) {
            is TrumpMode.Trump -> {
                val t = mode.suit
                val trumps = hand.count { it.suit == t }
                var pts = 0
                if (has(t, Rank.JACK)) pts += 20
                if (has(t, Rank.NINE)) pts += 15
                if (has(t, Rank.KING) && has(t, Rank.QUEEN)) pts += 20
                if (trumps >= 3) pts += 10
                pts += Suit.entries.count { it != t && has(it, Rank.ACE) } * 10
                pts
            }
            TrumpMode.NoTrump -> Suit.entries.sumOf { s ->
                (if (has(s, Rank.ACE)) 20 else 0) + (if (has(s, Rank.ACE) && has(s, Rank.TEN)) 10 else 0)
            }
            TrumpMode.AllTrump -> Suit.entries.sumOf { s ->
                (if (has(s, Rank.JACK)) 20 else 0) + (if (has(s, Rank.JACK) && has(s, Rank.NINE)) 10 else 0)
            }
        }
    }

    /** Points que ma main peut prendre en défense contre [mode]. */
    fun defensePoints(hand: List<Card>, mode: TrumpMode): Int {
        fun has(suit: Suit, rank: Rank) = Card(suit, rank) in hand
        return when (mode) {
            is TrumpMode.Trump -> {
                val t = mode.suit
                val trumps = hand.count { it.suit == t }
                var pts = 0
                if (has(t, Rank.JACK)) pts += 25
                if (has(t, Rank.NINE) && trumps >= 2) pts += 15
                if (has(t, Rank.ACE) && trumps >= 3) pts += 10
                pts += (trumps - 2).coerceAtLeast(0) * 5
                for (s in Suit.entries) {
                    if (s == t) continue
                    if (has(s, Rank.ACE)) pts += 15
                    if (has(s, Rank.ACE) && has(s, Rank.TEN)) pts += 10
                }
                pts
            }
            TrumpMode.NoTrump -> Suit.entries.sumOf { s ->
                val len = hand.count { it.suit == s }
                (if (has(s, Rank.ACE)) 20 else 0) +
                    (if (has(s, Rank.ACE) && has(s, Rank.TEN)) 10 else 0) +
                    (if (has(s, Rank.ACE) && has(s, Rank.TEN) && len >= 4) 10 else 0)
            }
            TrumpMode.AllTrump -> Suit.entries.sumOf { s ->
                (if (has(s, Rank.JACK)) 20 else 0) +
                    (if (has(s, Rank.NINE)) (if (has(s, Rank.JACK)) 10 else 5) else 0)
            }
        }
    }

    fun shouldCoinche(hand: List<Card>, contract: Contract): Boolean {
        if (contract.isCapot || contract.isGenerale) {
            // Il suffit d'un pli sûr pour faire chuter.
            return when (val mode = contract.trumpMode) {
                is TrumpMode.Trump -> Card(mode.suit, Rank.JACK) in hand
                TrumpMode.NoTrump -> hand.any { it.rank == Rank.ACE }
                TrumpMode.AllTrump -> hand.any { it.rank == Rank.JACK }
            }
        }
        val defense = defensePoints(hand, contract.trumpMode) + PARTNER_DEFENSE
        return defense >= CardValues.ROUND_POINTS_TOTAL - contract.points + COINCHE_MARGIN
    }

    private fun floor10(points: Int): Int = points.coerceAtLeast(0) / 10 * 10

    /** Palier « normal » (80 à 180) le plus haut ne dépassant pas [points], ou null si < 80. */
    private fun levelAtMost(points: Int): ContractLevel? =
        ContractLevel.entries
            .filter { it <= ContractLevel.L180 && it.points <= points }
            .maxOrNull()
}
