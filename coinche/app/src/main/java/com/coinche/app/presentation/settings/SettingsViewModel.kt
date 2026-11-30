package com.coinche.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coinche.domain.repository.SettingsRepository
import com.coinche.domain.rules.GameRules
import com.coinche.domain.settings.GameSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Chaque modification est écrite immédiatement ; elle s'applique à la prochaine partie. */
class SettingsViewModel(
    private val repository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<GameSettings> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameSettings())

    fun update(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch { repository.update(transform) }
    }

    fun updateRules(transform: (GameRules) -> GameRules) = update { it.copy(rules = transform(it.rules)) }

    fun setPlayerName(name: String) = update {
        it.copy(playerName = name.take(GameSettings.MAX_NAME_LENGTH).ifBlank { GameSettings.DEFAULT_NAME })
    }
}
