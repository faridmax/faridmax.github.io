package com.coinche.referee.firebase

import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomStatus
import com.coinche.protocol.DbPaths
import com.coinche.protocol.dto.ActionDto
import com.coinche.protocol.dto.HandDto
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.MetaDto
import com.coinche.protocol.dto.PresenceDto
import com.coinche.protocol.dto.PublicStateDto
import com.coinche.protocol.dto.SeatDto
import com.coinche.referee.RefereeStore
import com.coinche.referee.RoomSnapshot
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * Stockage de l'arbitre sur la Realtime Database via l'Admin SDK (droits complets, règles contournées).
 * Les DTO de `:protocol` sont (dé)sérialisés par le mapper Firebase (constructeur vide + propriétés `var`).
 */
class FirebaseRefereeStore(private val db: FirebaseDatabase) : RefereeStore {

    override fun load(code: RoomCode): RoomSnapshot {
        val room = read(db.getReference(DbPaths.room(code)))
        val hands = read(db.getReference(DbPaths.hands(code)))
        val presence = read(db.getReference(DbPaths.presence(code)))
        val seats = room.child("seats").mapChildren(SeatDto::class.java)
        val tokens = seats.values.mapNotNull { it.uid }.mapNotNull { uid ->
            (read(db.getReference(DbPaths.tokens(uid))).value as? Number)?.let { uid to it.toInt() }
        }.toMap()
        return RoomSnapshot(
            code = code,
            meta = room.child("meta").takeIf { it.exists() }?.getValue(MetaDto::class.java),
            seats = seats,
            members = room.child("members").mapChildren(MemberDto::class.java),
            public = room.child("public").takeIf { it.exists() }?.getValue(PublicStateDto::class.java),
            hands = hands.mapChildren(HandDto::class.java),
            presence = presence.mapChildren(PresenceDto::class.java),
            actions = room.child("actions").mapChildren(ActionDto::class.java),
            tokens = tokens,
        )
    }

    override fun apply(updates: Map<String, Any?>) {
        if (updates.isEmpty()) return
        db.reference.updateChildrenAsync(updates).get(TIMEOUT_S, TimeUnit.SECONDS)
    }

    override fun tryLock(code: RoomCode, owner: String, ttlMs: Long): Boolean {
        val result = CompletableFuture<Boolean>()
        db.getReference(DbPaths.refereeLock(code)).runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                @Suppress("UNCHECKED_CAST")
                val lock = current.value as? Map<String, Any?>
                val expiresAt = (lock?.get("expiresAt") as? Number)?.toLong() ?: 0L
                if (lock != null && lock["owner"] != owner && expiresAt > System.currentTimeMillis()) {
                    return Transaction.abort()
                }
                current.value = mapOf("owner" to owner, "expiresAt" to System.currentTimeMillis() + ttlMs)
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error != null) result.completeExceptionally(error.toException()) else result.complete(committed)
            }
        })
        return result.get(TIMEOUT_S, TimeUnit.SECONDS)
    }

    override fun unlock(code: RoomCode, owner: String) {
        val ref = db.getReference(DbPaths.refereeLock(code))
        if (read(ref).child("owner").value == owner) ref.removeValueAsync().get(TIMEOUT_S, TimeUnit.SECONDS)
    }

    override fun playingRooms(): List<RoomCode> {
        val query = db.getReference("rooms").orderByChild("meta/status").equalTo(RoomStatus.PLAYING.name)
        val result = CompletableFuture<DataSnapshot>()
        query.addListenerForSingleValueEvent(listener(result))
        return result.get(TIMEOUT_S, TimeUnit.SECONDS).children.mapNotNull { child ->
            child.key?.let { runCatching { RoomCode(it) }.getOrNull() }
        }
    }

    private fun read(ref: DatabaseReference): DataSnapshot {
        val result = CompletableFuture<DataSnapshot>()
        ref.addListenerForSingleValueEvent(listener(result))
        return result.get(TIMEOUT_S, TimeUnit.SECONDS)
    }

    private fun listener(result: CompletableFuture<DataSnapshot>) = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            result.complete(snapshot)
        }

        override fun onCancelled(error: DatabaseError) {
            result.completeExceptionally(error.toException())
        }
    }

    private fun <T> DataSnapshot.mapChildren(type: Class<T>): Map<String, T> =
        children.mapNotNull { child -> child.key?.let { key -> child.getValue(type)?.let { key to it } } }.toMap()

    private companion object {
        const val TIMEOUT_S = 20L
    }
}
