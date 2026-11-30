package com.coinche.app.presentation.components

import androidx.annotation.DrawableRes
import com.coinche.app.R
import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit

/**
 * Image de la face d'une carte (res/drawable-nodpi/card_<couleur>_<hauteur>.png).
 * Table explicite plutôt que getIdentifier() : une image manquante casse la compilation, pas la partie.
 */
@get:DrawableRes
val Card.faceDrawable: Int
    get() = when (suit) {
        Suit.HEARTS -> when (rank) {
            Rank.SEVEN -> R.drawable.card_hearts_seven
            Rank.EIGHT -> R.drawable.card_hearts_eight
            Rank.NINE -> R.drawable.card_hearts_nine
            Rank.TEN -> R.drawable.card_hearts_ten
            Rank.JACK -> R.drawable.card_hearts_jack
            Rank.QUEEN -> R.drawable.card_hearts_queen
            Rank.KING -> R.drawable.card_hearts_king
            Rank.ACE -> R.drawable.card_hearts_ace
        }
        Suit.DIAMONDS -> when (rank) {
            Rank.SEVEN -> R.drawable.card_diamonds_seven
            Rank.EIGHT -> R.drawable.card_diamonds_eight
            Rank.NINE -> R.drawable.card_diamonds_nine
            Rank.TEN -> R.drawable.card_diamonds_ten
            Rank.JACK -> R.drawable.card_diamonds_jack
            Rank.QUEEN -> R.drawable.card_diamonds_queen
            Rank.KING -> R.drawable.card_diamonds_king
            Rank.ACE -> R.drawable.card_diamonds_ace
        }
        Suit.SPADES -> when (rank) {
            Rank.SEVEN -> R.drawable.card_spades_seven
            Rank.EIGHT -> R.drawable.card_spades_eight
            Rank.NINE -> R.drawable.card_spades_nine
            Rank.TEN -> R.drawable.card_spades_ten
            Rank.JACK -> R.drawable.card_spades_jack
            Rank.QUEEN -> R.drawable.card_spades_queen
            Rank.KING -> R.drawable.card_spades_king
            Rank.ACE -> R.drawable.card_spades_ace
        }
        Suit.CLUBS -> when (rank) {
            Rank.SEVEN -> R.drawable.card_clubs_seven
            Rank.EIGHT -> R.drawable.card_clubs_eight
            Rank.NINE -> R.drawable.card_clubs_nine
            Rank.TEN -> R.drawable.card_clubs_ten
            Rank.JACK -> R.drawable.card_clubs_jack
            Rank.QUEEN -> R.drawable.card_clubs_queen
            Rank.KING -> R.drawable.card_clubs_king
            Rank.ACE -> R.drawable.card_clubs_ace
        }
    }
