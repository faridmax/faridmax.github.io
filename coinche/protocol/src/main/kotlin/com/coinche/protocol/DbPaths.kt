package com.coinche.protocol

import com.coinche.domain.model.Seat
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.RoomCode

/**
 * Chemins de la Realtime Database (voir docs/multijoueur/ARCHITECTURE.md et firebase/database.rules.json).
 * Les mains sont HORS de `rooms/` : un droit de lecture RTDB s'hérite et ne peut pas être retiré plus bas.
 */
object DbPaths {
    fun room(code: RoomCode) = "rooms/${code.value}"
    fun meta(code: RoomCode) = "${room(code)}/meta"
    fun members(code: RoomCode) = "${room(code)}/members"
    fun member(code: RoomCode, player: PlayerId) = "${members(code)}/${player.value}"
    fun seats(code: RoomCode) = "${room(code)}/seats"
    fun seat(code: RoomCode, seat: Seat) = "${seats(code)}/${seat.name}"
    fun public(code: RoomCode) = "${room(code)}/public"
    fun actions(code: RoomCode) = "${room(code)}/actions"
    fun action(code: RoomCode, key: String) = "${actions(code)}/$key"
    fun rejection(code: RoomCode, seat: Seat) = "${room(code)}/rejections/${seat.name}"

    /** Verrou de l'arbitre (une seule instance traite un salon à la fois) — inaccessible aux clients. */
    fun refereeLock(code: RoomCode) = "refereeLocks/${code.value}"

    /** Clé d'une intention de jeu : une seule par siège et par version d'état (anti double-clic, anti-rejeu). */
    fun actionKey(stateVersion: Long, seat: Seat) = "v${stateVersion}_${seat.name}"
    const val START_ACTION_KEY = "start"

    /** Main privée d'un siège : lisible uniquement par l'uid assis à ce siège. */
    fun hand(code: RoomCode, seat: Seat) = "hands/${code.value}/${seat.name}"
    fun hands(code: RoomCode) = "hands/${code.value}"

    fun presence(code: RoomCode) = "presence/${code.value}"
    fun presence(code: RoomCode, player: PlayerId) = "${presence(code)}/${player.value}"

    /** Dernier message vocal de chaque membre (un emplacement par joueur, écrasé à chaque envoi). */
    fun voice(code: RoomCode) = "voice/${code.value}"
    fun voice(code: RoomCode, player: PlayerId) = "${voice(code)}/${player.value}"

    /** Jetons d'un joueur : création à 1000 par le client, puis écrit par l'arbitre seulement. */
    fun tokens(uid: String) = "wallets/$uid/tokens"

    fun profile(uid: String) = "profiles/$uid"
    fun friendCode(code: String) = "friendCodes/$code"
    fun friends(uid: String) = "friends/$uid"
    fun friendRequests(uid: String) = "friendRequests/$uid"
    fun invites(uid: String) = "invites/$uid"

    fun userRoom(player: PlayerId) = "userRooms/${player.value}"
}
