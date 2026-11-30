package com.coinche.app.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coinche.domain.repository.StatsRepository
import com.coinche.domain.stats.PlayerStats
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StatsViewModel(
    private val repository: StatsRepository,
) : ViewModel() {

    val stats: StateFlow<PlayerStats> =
        repository.stats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerStats())

    fun reset() {
        viewModelScope.launch { repository.reset() }
    }
}
