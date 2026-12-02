package com.coinche.app.presentation.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coinche.domain.multiplayer.GameInvite
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.PlayerProfile
import com.coinche.domain.multiplayer.SocialRepository
import com.coinche.domain.repository.SettingsRepository
import com.coinche.domain.repository.StatsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ce que l'accueil montre du joueur local. */
data class HomePlayer(val name: String = "Vous", val avatar: Int = 0, val stars: Int = 1)

/** Accueil et amis : profil, jetons, demandes et invitations. Tout fonctionne en dégradé hors connexion. */
class HomeViewModel(
    settings: SettingsRepository,
    stats: StatsRepository,
    private val social: SocialRepository,
) : ViewModel() {

    private val playerFlow = combine(settings.settings, stats.stats) { s, st -> HomePlayer(s.playerName, s.avatar, st.stars) }
        .distinctUntilChanged()

    val player: StateFlow<HomePlayer> = playerFlow.stateIn(viewModelScope, SharingStarted.Eagerly, HomePlayer())

    val tokens: StateFlow<Int?> = social.observeTokens().whileShown(null)
    val friends: StateFlow<List<PlayerProfile>> = social.observeFriends().whileShown(emptyList())
    val requests: StateFlow<List<PlayerProfile>> = social.observeRequests().whileShown(emptyList())

    /** Invitations récentes seulement : un vieux salon est sans doute terminé. */
    val invites: StateFlow<List<GameInvite>> = social.observeInvites()
        .map { list -> list.filter { System.currentTimeMillis() - it.sentAt < INVITE_TTL_MS }.sortedByDescending { it.sentAt } }
        .whileShown(emptyList())

    private val _friendCode = MutableStateFlow<String?>(null)
    val friendCode: StateFlow<String?> = _friendCode.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        // Fiche publique tenue à jour ; hors connexion, on réessaie de temps en temps.
        viewModelScope.launch {
            playerFlow.collectLatest { p ->
                delay(PUBLISH_DELAY_MS) // regroupe les frappes du nom
                while (true) {
                    val result = social.publishProfile(p.name, p.avatar, p.stars)
                    result.onSuccess { _friendCode.value = it.friendCode }
                    if (result.isSuccess) break
                    delay(RETRY_MS)
                }
            }
        }
    }

    fun addFriend(code: String) = action("Demande envoyée") { social.requestFriend(code) }
    fun accept(id: PlayerId) = action("Ami ajouté") { social.acceptFriend(id) }
    fun decline(id: PlayerId) = action(null) { social.declineFriend(id) }
    fun remove(id: PlayerId) = action("Ami retiré") { social.removeFriend(id) }
    fun dismissInvite(from: PlayerId) = action(null) { social.dismissInvite(from) }

    private fun action(success: String?, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            block()
                .onSuccess { success?.let(_messages::tryEmit) }
                .onFailure { _messages.tryEmit(it.message ?: "Erreur réseau") }
        }
    }

    private fun <T> Flow<T>.whileShown(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    private companion object {
        const val PUBLISH_DELAY_MS = 1_000L
        const val RETRY_MS = 30_000L
        const val INVITE_TTL_MS = 15 * 60_000L
    }
}
