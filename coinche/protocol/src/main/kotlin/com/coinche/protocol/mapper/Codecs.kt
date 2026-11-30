package com.coinche.protocol.mapper

import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode

/** Donnée réseau illisible (base corrompue, client modifié, version incompatible). */
class ProtocolException(message: String) : IllegalArgumentException(message)

/** Cartes sur 2 caractères : hauteur `7 8 9 T J Q K A` + couleur `H D S C` (ex. « TH » = 10♥, « JS » = Valet ♠). */
object CardCodec {
    private val RANKS = mapOf(
        Rank.SEVEN to '7', Rank.EIGHT to '8', Rank.NINE to '9', Rank.TEN to 'T',
        Rank.JACK to 'J', Rank.QUEEN to 'Q', Rank.KING to 'K', Rank.ACE to 'A',
    )
    private val SUITS = mapOf(Suit.HEARTS to 'H', Suit.DIAMONDS to 'D', Suit.SPADES to 'S', Suit.CLUBS to 'C')
    private val RANK_OF = RANKS.entries.associate { (k, v) -> v to k }
    private val SUIT_OF = SUITS.entries.associate { (k, v) -> v to k }

    fun encode(card: Card): String = "${RANKS.getValue(card.rank)}${SUITS.getValue(card.suit)}"

    fun decode(code: String): Card {
        if (code.length != 2) throw ProtocolException("Code de carte invalide : « $code »")
        val rank = RANK_OF[code[0]] ?: throw ProtocolException("Hauteur inconnue : « $code »")
        val suit = SUIT_OF[code[1]] ?: throw ProtocolException("Couleur inconnue : « $code »")
        return Card(suit, rank)
    }

    fun encodeSuit(suit: Suit): String = SUITS.getValue(suit).toString()

    /** Mode de contrat : H D S C (atout), SA (Sans Atout), TA (Tout Atout). */
    fun encodeMode(mode: TrumpMode): String = when (mode) {
        is TrumpMode.Trump -> encodeSuit(mode.suit)
        TrumpMode.NoTrump -> "SA"
        TrumpMode.AllTrump -> "TA"
    }

    fun decodeMode(code: String): TrumpMode = when (code) {
        "SA" -> TrumpMode.NoTrump
        "TA" -> TrumpMode.AllTrump
        else -> TrumpMode.Trump(
            code.singleOrNull()?.let(SUIT_OF::get) ?: throw ProtocolException("Mode de contrat inconnu : « $code »"),
        )
    }
}

/** Nom d'énumération → valeur, avec une erreur explicite plutôt qu'un plantage obscur. */
internal inline fun <reified E : Enum<E>> enumOf(name: String?, field: String): E =
    enumValues<E>().firstOrNull { it.name == name }
        ?: throw ProtocolException("Valeur invalide pour $field : « $name »")
