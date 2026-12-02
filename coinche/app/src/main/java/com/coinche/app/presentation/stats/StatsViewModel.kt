package com.coinche.app.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coinche.domain.repository.SettingsRepository
import com.coinche.domain.repository.StatsRepository
import com.coinche.domain.settings.GameSettings
import com.coinche.domain.stats.PlayerStats
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StatsViewModel(
    private val repository: StatsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val stats: StateFlow<PlayerStats> =
        repository.stats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerStats())

    val settings: StateFlow<GameSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameSettings())

    fun setAvatar(id: Int) {
        viewModelScope.launch { settingsRepository.update { it.copy(avatar = id) } }
    }

    fun reset() {
        viewModelScope.launch { repository.reset() }
    }
}
