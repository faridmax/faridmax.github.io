package com.coinche.referee

import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomStatus
import com.coinche.protocol.dto.ActionDto
import com.coinche.protocol.dto.HandDto
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.MetaDto
import com.coinche.protocol.dto.PresenceDto
import com.coinche.protocol.dto.PublicStateDto
import com.coinche.protocol.dto.RejectionDto
import com.coinche.protocol.dto.SeatDto

/** Base en mémoire qui applique les mêmes chemins que la Realtime Database (un seul salon). */
class InMemoryRefereeStore(private val code: RoomCode) : RefereeStore {
    var meta: MetaDto? = null
    val seats = mutableMapOf<String, SeatDto>()
    val members = mutableMapOf<String, MemberDto>()
    var public: PublicStateDto? = null
    val hands = mutableMapOf<String, HandDto>()
    val presence = mutableMapOf<String, PresenceDto>()
    val actions = mutableMapOf<String, ActionDto>()
    val rejections = mutableMapOf<String, RejectionDto>()
    val tokens = mutableMapOf<String, Int>()
    var writes = 0

    override fun load(code: RoomCode) = RoomSnapshot(
        code = code,
        meta = meta?.copy(),
        seats = seats.mapValues { it.value.copy() },
        members = members.toMap(),
        public = public?.copy(),
        hands = hands.toMap(),
        presence = presence.toMap(),
        actions = actions.toMap(),
        tokens = tokens.toMap(),
    )

    override fun apply(updates: Map<String, Any?>) {
        writes++
        updates.forEach { (path, value) -> applyOne(path.split('/'), value, path) }
    }

    private fun applyOne(s: List<String>, v: Any?, path: String) {
        if (s[0] == "wallets") {
            tokens[s[1]] = v as Int
            return
        }
        require(s.size >= 2 && s[1] == code.value) { "Mauvais salon : $path" }
        when {
            s[0] == "hands" && s.size == 3 -> if (v == null) hands.remove(s[2]) else hands[s[2]] = v as HandDto
            s[0] != "rooms" -> error("Chemin inattendu : $path")
            s.size == 3 && s[2] == "public" -> public = v as PublicStateDto
            s.size == 4 && s[2] == "actions" -> if (v == null) actions.remove(s[3]) else actions[s[3]] = v as ActionDto
            s.size == 4 && s[2] == "rejections" -> if (v == null) rejections.remove(s[3]) else rejections[s[3]] = v as RejectionDto
            s.size == 4 && s[2] == "meta" && s[3] == "status" -> meta = meta!!.copy(status = v as String)
            s.size == 4 && s[2] == "meta" && s[3] == "pot" -> meta = meta!!.copy(pot = v as Int)
            s.size == 4 && s[2] == "seats" -> if (v == null) seats.remove(s[3]) else seats[s[3]] = v as SeatDto
            s.size == 5 && s[2] == "seats" && s[4] == "botControlled" -> seats[s[3]] = seats.getValue(s[3]).copy(botControlled = v as Boolean)
            s.size == 5 && s[2] == "seats" && s[4] == "connected" -> seats[s[3]] = seats.getValue(s[3]).copy(connected = v as Boolean)
            else -> error("Chemin inattendu : $path")
        }
    }

    override fun tryLock(code: RoomCode, owner: String, ttlMs: Long) = true
    override fun unlock(code: RoomCode, owner: String) = Unit
    override fun playingRooms() = if (meta?.status == RoomStatus.PLAYING.name) listOf(code) else emptyList()
}
