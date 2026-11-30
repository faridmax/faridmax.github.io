package com.coinche.data

import android.content.Context
import com.coinche.domain.model.GameState
import com.coinche.domain.repository.GameSaveRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Partie en cours sérialisée en JSON dans un fichier privé de l'application.
 * Écriture atomique (fichier temporaire puis renommage) : une coupure en pleine écriture
 * ne corrompt jamais la sauvegarde précédente.
 */
class FileGameSaveRepository(
    private val file: File,
    private val json: Json = DefaultJson,
) : GameSaveRepository {

    private val mutex = Mutex()

    override suspend fun load(): GameState? = io {
        if (!file.exists()) return@io null
        runCatching { json.decodeFromString(SavedGame.serializer(), file.readText()) }
            .getOrNull()
            ?.takeIf { it.version == FORMAT_VERSION }
            ?.state
            ?: run {
                file.delete() // format obsolète ou fichier corrompu : on repart à zéro
                null
            }
    }

    override suspend fun save(state: GameState) = io {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(SavedGame.serializer(), SavedGame(FORMAT_VERSION, state)))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
        Unit
    }

    override suspend fun clear() = io {
        file.delete()
        Unit
    }

    private suspend fun <T> io(block: () -> T): T =
        withContext(Dispatchers.IO) { mutex.withLock { block() } }

    @Serializable
    private data class SavedGame(val version: Int, val state: GameState)

    companion object {
        /** À incrémenter à chaque changement incompatible du modèle : les anciennes sauvegardes sont ignorées. */
        const val FORMAT_VERSION = 2 // v2 : sens de jeu inversé (Sud → Ouest → Nord → Est)

        val DefaultJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun create(context: Context): FileGameSaveRepository =
            FileGameSaveRepository(File(context.filesDir, "current_game.json"))
    }
}
