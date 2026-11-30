package com.coinche.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.coinche.domain.repository.StatsRepository
import com.coinche.domain.stats.PlayerStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Statistiques persistées dans un DataStore Preferences séparé (« stats.preferences_pb »). */
class DataStoreStatsRepository(
    private val dataStore: DataStore<Preferences>,
) : StatsRepository {

    override val stats: Flow<PlayerStats> = dataStore.data.map { it.toStats() }

    override suspend fun update(transform: (PlayerStats) -> PlayerStats) {
        dataStore.edit { prefs -> prefs.write(transform(prefs.toStats())) }
    }

    override suspend fun reset() {
        dataStore.edit { it.clear() }
    }

    private object Keys {
        val GAMES_PLAYED = intPreferencesKey("games_played")
        val GAMES_WON = intPreferencesKey("games_won")
        val ROUNDS_PLAYED = intPreferencesKey("rounds_played")
        val MY_CONTRACTS = intPreferencesKey("my_contracts")
        val MY_CONTRACTS_MADE = intPreferencesKey("my_contracts_made")
        val TEAM_CONTRACTS = intPreferencesKey("team_contracts")
        val TEAM_CONTRACTS_MADE = intPreferencesKey("team_contracts_made")
        val OPPONENT_CONTRACTS_SET = intPreferencesKey("opponent_contracts_set")
        val COINCHES = intPreferencesKey("coinches_by_team")
        val CAPOTS = intPreferencesKey("capots_by_team")
        val TOTAL_POINTS = intPreferencesKey("total_points")
        val BEST_ROUND = intPreferencesKey("best_round")
    }

    private fun Preferences.toStats() = PlayerStats(
        gamesPlayed = this[Keys.GAMES_PLAYED] ?: 0,
        gamesWon = this[Keys.GAMES_WON] ?: 0,
        roundsPlayed = this[Keys.ROUNDS_PLAYED] ?: 0,
        myContracts = this[Keys.MY_CONTRACTS] ?: 0,
        myContractsMade = this[Keys.MY_CONTRACTS_MADE] ?: 0,
        teamContracts = this[Keys.TEAM_CONTRACTS] ?: 0,
        teamContractsMade = this[Keys.TEAM_CONTRACTS_MADE] ?: 0,
        opponentContractsSet = this[Keys.OPPONENT_CONTRACTS_SET] ?: 0,
        coinchesByTeam = this[Keys.COINCHES] ?: 0,
        capotsByTeam = this[Keys.CAPOTS] ?: 0,
        totalPointsScored = this[Keys.TOTAL_POINTS] ?: 0,
        bestRoundScore = this[Keys.BEST_ROUND] ?: 0,
    )

    private fun MutablePreferences.write(s: PlayerStats) {
        this[Keys.GAMES_PLAYED] = s.gamesPlayed
        this[Keys.GAMES_WON] = s.gamesWon
        this[Keys.ROUNDS_PLAYED] = s.roundsPlayed
        this[Keys.MY_CONTRACTS] = s.myContracts
        this[Keys.MY_CONTRACTS_MADE] = s.myContractsMade
        this[Keys.TEAM_CONTRACTS] = s.teamContracts
        this[Keys.TEAM_CONTRACTS_MADE] = s.teamContractsMade
        this[Keys.OPPONENT_CONTRACTS_SET] = s.opponentContractsSet
        this[Keys.COINCHES] = s.coinchesByTeam
        this[Keys.CAPOTS] = s.capotsByTeam
        this[Keys.TOTAL_POINTS] = s.totalPointsScored
        this[Keys.BEST_ROUND] = s.bestRoundScore
    }

    companion object {
        fun create(context: Context): DataStoreStatsRepository =
            DataStoreStatsRepository(
                PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("stats") },
            )
    }
}
