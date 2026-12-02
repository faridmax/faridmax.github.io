package com.coinche.protocol.dto

/*
 * DTO du salon. Forme exacte des nœuds RTDB : propriétés `var` avec valeurs par défaut
 * (constructeur sans argument, exigé par la désérialisation Firebase), types simples
 * (String, Long, Int, Boolean, List, Map à clés String), énumérations stockées par leur nom.
 */

/** rooms/{code}/meta — créé par l'hôte (status = LOBBY), puis modifié par l'arbitre seulement. */
data class MetaDto(
    var code: String = "",
    var hostUid: String = "",
    var status: String = "LOBBY",
    var createdAt: Long = 0,
    var rules: RulesDto = RulesDto(),
    /** Pot de jetons, posé par l'arbitre au lancement (0 : partie sans mise). */
    var pot: Int = 0,
)

/** Variantes de règles (miroir de GameRules). */
data class RulesDto(
    var targetScore: Int = 2000,
    var scoringMode: String = "POINTS_PLUS_CONTRACT",
    var announcementsEnabled: Boolean = true,
    var autoDeclareAnnouncements: Boolean = false,
    var beloteInAllTrump: Boolean = true,
    var allowOverbidAfterCoinche: Boolean = false,
    var partnerMasterFreesPlayer: Boolean = true,
)

/** rooms/{code}/members/{uid} */
data class MemberDto(
    var name: String = "",
    var joinedAt: Long = 0,
)

/**
 * rooms/{code}/seats/{SOUTH|WEST|NORTH|EAST}
 * - pris par un client en lobby : uid = lui, botControlled = false ;
 * - siège vide au lancement : uid = null, botControlled = true (bot permanent) ;
 * - joueur déconnecté en partie : uid conservé (réservé, il relit sa main en revenant), botControlled = true.
 */
data class SeatDto(
    var uid: String? = null,
    var name: String = "",
    var botControlled: Boolean = false,
    var connected: Boolean = true,
    var claimedAt: Long = 0,
)

/**
 * rooms/{code}/actions/{v<stateVersion>_<SIÈGE> | start} — intention d'un client, consommée par l'arbitre.
 * Champs utiles selon [type] : START → fillWithBots ; BID → bidType (+ level, mode pour TAKE) ;
 * PLAY → card ; DECLARE → aucun.
 */
data class ActionDto(
    var uid: String = "",
    var type: String = "",
    var seat: String? = null,
    var stateVersion: Long? = null,
    var createdAt: Long = 0,
    var fillWithBots: Boolean? = null,
    var bidType: String? = null,
    var level: String? = null,
    var mode: String? = null,
    var card: String? = null,
) {
    companion object {
        const val START = "START"
        const val BID = "BID"
        const val PLAY = "PLAY"
        const val DECLARE = "DECLARE"
    }
}

/**
 * rooms/{code}/rejections/{siège} — écrit par l'arbitre quand il refuse une intention de ce siège
 * (coup illégal, état périmé…). [stateVersion] = version de l'état au moment du refus.
 */
data class RejectionDto(
    var reason: String = "",
    var stateVersion: Long = 0,
    var at: Long = 0,
)

/** presence/{code}/{uid} — écrit par le client et par son onDisconnect(). */
data class PresenceDto(
    var online: Boolean = false,
    var lastChanged: Long = 0,
)

/** userRooms/{uid} — dernier salon rejoint, pour « Reprendre la partie en ligne ». */
data class UserRoomDto(
    var code: String = "",
    var joinedAt: Long = 0,
)
