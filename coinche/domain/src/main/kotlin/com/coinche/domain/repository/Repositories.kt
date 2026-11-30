package com.coinche.domain.repository

import com.coinche.domain.model.GameState
import com.coinche.domain.settings.GameSettings
import com.coinche.domain.stats.PlayerStats
import kotlinx.coroutines.flow.Flow

/**
 * Ports de persistance (Clean Architecture) : le domaine définit les interfaces,
 * le module :data les implémente (DataStore, fichier JSON). Les mises à jour sont atomiques.
 */
interface SettingsRepository {
    val settings: Flow<GameSettings>
    suspend fun update(transform: (GameSettings) -> GameSettings)
}

interface StatsRepository {
    val stats: Flow<PlayerStats>
    suspend fun update(transform: (PlayerStats) -> PlayerStats)
    suspend fun reset()
}

/** Partie en cours, pour la reprendre après la fermeture de l'application. */
interface GameSaveRepository {
    /** Partie sauvegardée, ou null (aucune, ou format illisible : elle est alors supprimée). */
    suspend fun load(): GameState?
    suspend fun save(state: GameState)
    suspend fun clear()
}
