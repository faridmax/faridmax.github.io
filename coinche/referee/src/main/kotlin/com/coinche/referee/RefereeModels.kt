package com.coinche.referee

import com.coinche.domain.multiplayer.RoomCode
import com.coinche.protocol.dto.ActionDto
import com.coinche.protocol.dto.HandDto
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.MetaDto
import com.coinche.protocol.dto.PresenceDto
import com.coinche.protocol.dto.PublicStateDto
import com.coinche.protocol.dto.SeatDto

/** Tout ce que l'arbitre lit d'un salon (il voit les 4 mains : l'Admin SDK contourne les règles). */
data class RoomSnapshot(
    val code: RoomCode,
    val meta: MetaDto?,
    val seats: Map<String, SeatDto> = emptyMap(),
    val members: Map<String, MemberDto> = emptyMap(),
    val public: PublicStateDto? = null,
    val hands: Map<String, HandDto> = emptyMap(),
    val presence: Map<String, PresenceDto> = emptyMap(),
    val actions: Map<String, ActionDto> = emptyMap(),
    /** Jetons des joueurs assis (uid → solde) ; absent = porte-jetons pas encore créé. */
    val tokens: Map<String, Int> = emptyMap(),
)

/**
 * Décision de l'arbitre : écritures multi-chemins à appliquer atomiquement (chemin absolu → valeur,
 * `null` = suppression), à ne pas appliquer avant [notBefore] (horloge de l'arbitre, en ms).
 * Le délai sert à rythmer la partie (animations côté clients) : l'arbitre attend puis RECALCULE la décision.
 */
data class RefereeOutcome(
    val updates: Map<String, Any?>,
    val notBefore: Long = 0,
    val summary: String,
)

/** Rythme de la partie en ligne (aligné sur les animations de l'appli). */
data class RefereeTiming(
    /** Distribution animée côté client : personne ne joue avant. */
    val dealAnimationMs: Long = 4_200,
    val botMoveMs: Long = 900,
    val trickDisplayMs: Long = 1_500,
    val redealMs: Long = 2_000,
    /** Animation de fin de donne (2,4 à 3,6 s côté client) puis 3 s de bilan. */
    val nextRoundMs: Long = 6_500,
    /** Délai avant qu'un bot remplace un joueur déconnecté. */
    val disconnectGraceMs: Long = 15_000,
    /** Joueur connecté mais inactif : l'arbitre joue pour lui au-delà de ce délai. */
    val turnTimeoutMs: Long = 45_000,
)
