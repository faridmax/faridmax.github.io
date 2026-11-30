package com.coinche.domain.rules

import com.coinche.domain.model.Card
import com.coinche.domain.model.PlayedCard
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode

/**
 * Valeur (points) et force (ordre de prise) des cartes selon le contrat.
 * Fonctions pures, sans état : utilisées par le moteur, le calcul des scores et l'IA.
 *
 * | Hauteur | Atout | Hors atout | Tout Atout | Sans Atout |
 * |---------|-------|------------|------------|------------|
 * | Valet   |  20   |     2      |     14     |      2     |
 * | 9       |  14   |     0      |      9     |      0     |
 * | As      |  11   |    11      |      6     |     19     |
 * | 10      |  10   |    10      |      5     |     10     |
 * | Roi     |   4   |     4      |      3     |      4     |
 * | Dame    |   3   |     3      |      1     |      3     |
 * | 8 / 7   |   0   |     0      |      0     |      0     |
 *
 * Chaque mode totalise 152 points de cartes + 10 de der = 162.
 */
object CardValues {

    const val DIX_DE_DER = 10
    const val CARD_POINTS_TOTAL = 152
    const val ROUND_POINTS_TOTAL = CARD_POINTS_TOTAL + DIX_DE_DER // 162

    // ---------------------------------------------------------------------------------------
    // Points
    // ---------------------------------------------------------------------------------------

    /** Points d'une carte pour le contrat donné. */
    fun points(card: Card, trumpMode: TrumpMode): Int = when (trumpMode) {
        is TrumpMode.Trump ->
            if (card.suit == trumpMode.suit) trumpPoints(card.rank) else plainPoints(card.rank)
        TrumpMode.NoTrump -> noTrumpPoints(card.rank)
        TrumpMode.AllTrump -> allTrumpPoints(card.rank)
    }

    fun sumPoints(cards: Collection<Card>, trumpMode: TrumpMode): Int =
        cards.sumOf { points(it, trumpMode) }

    private fun trumpPoints(rank: Rank): Int = when (rank) {
        Rank.JACK -> 20
        Rank.NINE -> 14
        Rank.ACE -> 11
        Rank.TEN -> 10
        Rank.KING -> 4
        Rank.QUEEN -> 3
        Rank.EIGHT, Rank.SEVEN -> 0
    }

    private fun plainPoints(rank: Rank): Int = when (rank) {
        Rank.ACE -> 11
        Rank.TEN -> 10
        Rank.KING -> 4
        Rank.QUEEN -> 3
        Rank.JACK -> 2
        Rank.NINE, Rank.EIGHT, Rank.SEVEN -> 0
    }

    private fun allTrumpPoints(rank: Rank): Int = when (rank) {
        Rank.JACK -> 14
        Rank.NINE -> 9
        Rank.ACE -> 6
        Rank.TEN -> 5
        Rank.KING -> 3
        Rank.QUEEN -> 1
        Rank.EIGHT, Rank.SEVEN -> 0
    }

    private fun noTrumpPoints(rank: Rank): Int = when (rank) {
        Rank.ACE -> 19
        Rank.TEN -> 10
        Rank.KING -> 4
        Rank.QUEEN -> 3
        Rank.JACK -> 2
        Rank.NINE, Rank.EIGHT, Rank.SEVEN -> 0
    }

    // ---------------------------------------------------------------------------------------
    // Force
    // ---------------------------------------------------------------------------------------

    /** Ordre à l'atout, du plus faible au plus fort : 7, 8, D, R, 10, A, 9, V. */
    private val TRUMP_ORDER: List<Rank> = listOf(
        Rank.SEVEN, Rank.EIGHT, Rank.QUEEN, Rank.KING, Rank.TEN, Rank.ACE, Rank.NINE, Rank.JACK,
    )

    /** Ordre hors atout, du plus faible au plus fort : 7, 8, 9, V, D, R, 10, A. */
    private val PLAIN_ORDER: List<Rank> = listOf(
        Rank.SEVEN, Rank.EIGHT, Rank.NINE, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.TEN, Rank.ACE,
    )

    /** La carte est-elle un atout (au sens « peut couper ») ? Faux en SA comme en TA. */
    fun isTrump(card: Card, trumpMode: TrumpMode): Boolean =
        trumpMode is TrumpMode.Trump && card.suit == trumpMode.suit

    /** La couleur de la carte suit-elle l'ordre de l'atout (V, 9, A…) ? Vrai pour l'atout et pour tout en TA. */
    fun usesTrumpOrder(card: Card, trumpMode: TrumpMode): Boolean = when (trumpMode) {
        is TrumpMode.Trump -> card.suit == trumpMode.suit
        TrumpMode.NoTrump -> false
        TrumpMode.AllTrump -> true
    }

    /**
     * Force intrinsèque d'une carte DANS SA COULEUR (0 = 7, 7 = la plus forte).
     * Permet de comparer deux cartes d'une même couleur, ou de savoir si l'on « monte » à l'atout.
     */
    fun rankStrength(card: Card, trumpMode: TrumpMode): Int =
        if (usesTrumpOrder(card, trumpMode)) TRUMP_ORDER.indexOf(card.rank)
        else PLAIN_ORDER.indexOf(card.rank)

    /**
     * Force d'une carte dans un pli dont la couleur demandée est [ledSuit].
     * - Atout (contrat couleur) : 100 + force  → bat toujours la couleur demandée.
     * - Couleur demandée       :  10 + force.
     * - Défausse               :   0          → ne peut jamais remporter le pli.
     */
    fun trickStrength(card: Card, trumpMode: TrumpMode, ledSuit: Suit): Int = when {
        isTrump(card, trumpMode) -> TRUMP_BASE + rankStrength(card, trumpMode)
        card.suit == ledSuit -> LED_BASE + rankStrength(card, trumpMode)
        else -> 0
    }

    /** [challenger] bat-il [current] dans un pli de couleur demandée [ledSuit] ? */
    fun beats(challenger: Card, current: Card, trumpMode: TrumpMode, ledSuit: Suit): Boolean =
        trickStrength(challenger, trumpMode, ledSuit) > trickStrength(current, trumpMode, ledSuit)

    /** Carte maîtresse parmi les cartes posées (la première carte fixe la couleur demandée). */
    fun winningPlay(plays: List<PlayedCard>, trumpMode: TrumpMode): PlayedCard? {
        val ledSuit = plays.firstOrNull()?.card?.suit ?: return null
        return plays.maxBy { trickStrength(it.card, trumpMode, ledSuit) }
    }

    /** Trie une main pour l'affichage : par couleur, puis de la plus forte à la plus faible. */
    fun sortForDisplay(hand: List<Card>, trumpMode: TrumpMode?): List<Card> {
        val mode = trumpMode ?: TrumpMode.NoTrump
        val suitOrder = listOf(Suit.SPADES, Suit.HEARTS, Suit.CLUBS, Suit.DIAMONDS) // alterne rouge/noir
        return hand.sortedWith(
            compareBy<Card> { suitOrder.indexOf(it.suit) }
                .thenByDescending { rankStrength(it, mode) },
        )
    }

    private const val TRUMP_BASE = 100
    private const val LED_BASE = 10
}

// Extensions de confort pour le moteur et l'IA.
fun Card.points(trumpMode: TrumpMode): Int = CardValues.points(this, trumpMode)
fun Card.isTrump(trumpMode: TrumpMode): Boolean = CardValues.isTrump(this, trumpMode)
fun Card.rankStrength(trumpMode: TrumpMode): Int = CardValues.rankStrength(this, trumpMode)
fun Card.trickStrength(trumpMode: TrumpMode, ledSuit: Suit): Int =
    CardValues.trickStrength(this, trumpMode, ledSuit)
