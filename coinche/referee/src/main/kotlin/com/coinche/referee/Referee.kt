package com.coinche.referee

import com.coinche.domain.multiplayer.RoomCode
import java.util.UUID
import java.util.logging.Logger

/** Accès au stockage, abstrait pour tester l'arbitre sans Firebase (voir FirebaseRefereeStore). */
interface RefereeStore {
    fun load(code: RoomCode): RoomSnapshot

    /** Écriture multi-chemins ATOMIQUE (tout ou rien). */
    fun apply(updates: Map<String, Any?>)

    /** Verrou exclusif par salon, avec expiration (une instance plantée ne bloque pas le salon). */
    fun tryLock(code: RoomCode, owner: String, ttlMs: Long): Boolean
    fun unlock(code: RoomCode, owner: String)

    /** Salons en cours de partie (balayage périodique : joueurs inactifs). */
    fun playingRooms(): List<RoomCode>
}

/**
 * Orchestration de l'arbitre : « vider la file » d'un salon sous verrou.
 *
 * Chaque déclenchement (nouvelle intention, changement de présence, balayage) appelle [drain] :
 * on prend le verrou, puis on boucle — intention la plus ancienne d'abord, sinon étape automatique
 * (bot, ramassage, donne suivante) — jusqu'à devoir attendre un humain. Si le verrou est déjà pris,
 * l'instance qui le détient traitera aussi notre intention : on s'arrête.
 */
class Referee(
    private val store: RefereeStore,
    private val core: RefereeCore = RefereeCore(),
    private val timing: RefereeTiming = RefereeTiming(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
    /** Durée maximale de traitement par déclenchement (une Cloud Function a un délai d'exécution limité). */
    private val maxRunMs: Long = 8 * 60_000,
) {
    private val log = Logger.getLogger("Referee")

    fun drain(code: RoomCode) {
        val owner = UUID.randomUUID().toString()
        repeat(MAX_LOCK_ROUNDS) {
            if (!store.tryLock(code, owner, LOCK_TTL_MS)) return
            try {
                runLoop(code)
            } finally {
                store.unlock(code, owner)
            }
            // Une intention arrivée pendant qu'on relâchait le verrou ? On repasse.
            if (store.load(code).actions.isEmpty()) return
        }
    }

    /** Changement de connexion d'un joueur (déclencheur sur presence/{code}/{uid}). */
    fun onPresenceChanged(code: RoomCode, uid: String) {
        val snap = store.load(code)
        val presence = snap.presence[uid] ?: return
        if (!presence.online) {
            // Délai de grâce : un simple changement de réseau ne doit pas donner la main à un bot.
            sleeper(timing.disconnectGraceMs)
            val again = store.load(code).presence[uid] ?: return
            if (again.online || again.lastChanged != presence.lastChanged) return
        }
        val current = store.load(code)
        core.handlePresence(current, uid, presence.online)?.let {
            store.apply(it.updates)
            log.info("[${code.value}] ${it.summary}")
        }
        drain(code)
    }

    /** Balayage périodique : fait jouer les bots pour les joueurs inactifs, débloque les salons. */
    fun sweep() {
        store.playingRooms().forEach { code -> runCatching { drain(code) }.onFailure { log.warning("[${code.value}] $it") } }
    }

    private fun runLoop(code: RoomCode) {
        val deadline = clock() + maxRunMs
        var steps = 0
        while (steps++ < MAX_STEPS && clock() < deadline) {
            val snap = store.load(code)
            val pending = snap.actions.entries.minByOrNull { it.value.createdAt }
            val now = clock()
            val outcome = if (pending != null) {
                core.handleAction(snap, pending.key, pending.value, now)
            } else {
                core.nextAutomaticStep(snap, now) ?: return // on attend un humain
            }
            if (outcome.notBefore > now) {
                // On attend PUIS on recalcule sur l'état relu : jamais de décision prise sur un état périmé.
                sleeper(outcome.notBefore - now)
                continue
            }
            store.apply(outcome.updates)
            log.info("[${code.value}] ${outcome.summary}")
        }
    }

    private companion object {
        const val MAX_LOCK_ROUNDS = 5
        const val MAX_STEPS = 2_000
        const val LOCK_TTL_MS = 9 * 60_000L
    }
}
