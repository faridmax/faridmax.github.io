package com.coinche.domain.ai

import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode

/**
 * Estimation, pour un mode donné, des points que l'équipe peut espérer faire grâce à cette main.
 * [ownPoints] est l'apport de la main ; on y ajoute l'apport moyen supposé du partenaire.
 */
data class HandEvaluation(
    val trumpMode: TrumpMode,
    val ownPoints: Int,
    /** La main a-t-elle la structure minimale pour prendre dans ce mode ? */
    val biddable: Boolean,
) {
    val estimatedContract: Int get() = ownPoints + HandEvaluator.PARTNER_EXPECTATION
}

/**
 * Heuristiques d'évaluation (à calibrer avec le tournoi de bots) :
 *
 * - Couleur : Valet 30, 9 20 (10 s'il est seul), As 15, autres atouts 5, +10 par atout au-delà de 4,
 *   Belote 20 ; à côté : As 15, As + 10 +10 ; coupe franche +10, singleton +5 (avec 3 atouts ou plus).
 *   Structure minimale : Valet + 1 atout, ou 9 + As + 1 atout, ou 5 atouts.
 * - Sans Atout : As 22, As + 10 +12, As + 10 + Roi +5, longueur maîtresse +8 par carte au-delà de 3.
 *   Structure minimale : 3 As, ou 2 As avec une longue maîtresse.
 * - Tout Atout : Valet 25, 9 avec son Valet 15 (6 sinon), As avec Valet + 9 +5, Roi + Dame +10.
 *   Structure minimale : 2 Valets et au moins 3 cartes parmi Valets et 9.
 */
object HandEvaluator {

    const val PARTNER_EXPECTATION = 25

    fun evaluate(hand: List<Card>, trumpMode: TrumpMode): HandEvaluation = when (trumpMode) {
        is TrumpMode.Trump -> evaluateTrump(hand, trumpMode)
        TrumpMode.NoTrump -> evaluateNoTrump(hand)
        TrumpMode.AllTrump -> evaluateAllTrump(hand)
    }

    /** Meilleur mode jouable, ou null si la main ne permet aucune prise. */
    fun best(hand: List<Card>): HandEvaluation? =
        TrumpMode.ALL.map { evaluate(hand, it) }
            .filter { it.biddable }
            .maxByOrNull { it.ownPoints }

    private fun List<Card>.has(suit: Suit, rank: Rank): Boolean = contains(Card(suit, rank))

    private fun evaluateTrump(hand: List<Card>, mode: TrumpMode.Trump): HandEvaluation {
        val t = mode.suit
        val trumps = hand.filter { it.suit == t }
        val n = trumps.size
        val jack = hand.has(t, Rank.JACK)
        val nine = hand.has(t, Rank.NINE)
        val ace = hand.has(t, Rank.ACE)

        var pts = 0
        if (jack) pts += 30
        if (nine) pts += if (jack || n >= 3) 20 else 10
        if (ace) pts += if (n >= 3) 15 else 10
        pts += trumps.count { it.rank != Rank.JACK && it.rank != Rank.NINE && it.rank != Rank.ACE } * 5
        if (n >= 5) pts += 10 * (n - 4)
        if (hand.has(t, Rank.KING) && hand.has(t, Rank.QUEEN)) pts += 20

        for (suit in Suit.entries) {
            if (suit == t) continue
            val side = hand.filter { it.suit == suit }
            val sideAce = hand.has(suit, Rank.ACE)
            if (n >= 3) {
                if (side.isEmpty()) pts += 10
                else if (side.size == 1 && !sideAce) pts += 5
            }
            if (sideAce) pts += 15
            if (sideAce && hand.has(suit, Rank.TEN)) pts += 10
        }

        val biddable = (jack && n >= 2) || (nine && ace && n >= 3) || n >= 5
        return HandEvaluation(mode, pts, biddable)
    }

    private fun evaluateNoTrump(hand: List<Card>): HandEvaluation {
        var pts = 0
        var aces = 0
        var strongLongSuit = false
        for (suit in Suit.entries) {
            val cards = hand.filter { it.suit == suit }
            val ace = hand.has(suit, Rank.ACE)
            val ten = hand.has(suit, Rank.TEN)
            if (ace) {
                pts += 22
                aces++
            }
            if (ace && ten) {
                pts += 12
                if (hand.has(suit, Rank.KING)) pts += 5
                if (cards.size > 3) {
                    pts += 8 * (cards.size - 3)
                    strongLongSuit = true
                }
            }
        }
        val biddable = aces >= 3 || (aces >= 2 && strongLongSuit)
        return HandEvaluation(TrumpMode.NoTrump, pts, biddable)
    }

    private fun evaluateAllTrump(hand: List<Card>): HandEvaluation {
        var pts = 0
        var jacks = 0
        var nines = 0
        for (suit in Suit.entries) {
            val jack = hand.has(suit, Rank.JACK)
            val nine = hand.has(suit, Rank.NINE)
            if (jack) {
                pts += 25
                jacks++
            }
            if (nine) {
                pts += if (jack) 15 else 6
                nines++
            }
            if (jack && nine && hand.has(suit, Rank.ACE)) pts += 5
            if (hand.has(suit, Rank.KING) && hand.has(suit, Rank.QUEEN)) pts += 10
        }
        val biddable = jacks >= 2 && jacks + nines >= 3
        return HandEvaluation(TrumpMode.AllTrump, pts, biddable)
    }
}
