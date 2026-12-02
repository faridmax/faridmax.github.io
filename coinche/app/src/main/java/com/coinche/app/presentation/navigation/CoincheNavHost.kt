package com.coinche.app.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coinche.app.presentation.components.Avatars
import com.coinche.app.presentation.components.LocalSeatAvatars
import com.coinche.app.presentation.components.TargetScoreDialog
import com.coinche.app.presentation.friends.FriendsScreen
import com.coinche.app.presentation.game.GameRoute
import com.coinche.app.presentation.game.GameViewModel
import com.coinche.app.presentation.menu.HomeViewModel
import com.coinche.app.presentation.menu.MenuScreen
import com.coinche.app.presentation.online.OnlineRoute
import com.coinche.app.presentation.online.OnlineViewModel
import com.coinche.app.presentation.rules.RulesScreen
import com.coinche.app.presentation.settings.SettingsScreen
import com.coinche.app.presentation.stats.StatsScreen
import com.coinche.domain.model.Seat
import com.coinche.domain.multiplayer.PlayerProfile
import org.koin.androidx.compose.koinViewModel

enum class Screen { MENU, GAME, ONLINE, SETTINGS, STATS, RULES, FRIENDS }

/**
 * Navigation minimale (écrans à plat, pas d'arguments) : un état sauvegardé + Crossfade.
 * Les ViewModels sont obtenus ici, à la portée de l'Activity, pour que la partie en cours
 * survive aux allers-retours vers le menu (bouton « Reprendre »).
 */
@Composable
fun CoincheNavHost() {
    var screen by rememberSaveable { mutableStateOf(Screen.MENU) }
    val gameViewModel: GameViewModel = koinViewModel()
    val homeViewModel: HomeViewModel = koinViewModel()
    val onlineViewModel: OnlineViewModel = koinViewModel()
    val canResume by gameViewModel.hasGameInProgress.collectAsStateWithLifecycle()
    val player by homeViewModel.player.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var inviting by remember { mutableStateOf<PlayerProfile?>(null) }
    val toMenu: () -> Unit = { screen = Screen.MENU }
    val toSettings: () -> Unit = { screen = Screen.SETTINGS }

    // Après une mort du processus, on repasse par le menu : la sauvegarde se recharge en
    // arrière-plan et le bouton « Reprendre » apparaît dès qu'elle est prête.
    LaunchedEffect(Unit) {
        if (screen == Screen.GAME && !gameViewModel.hasGameInProgress.value) screen = Screen.MENU
    }
    LaunchedEffect(homeViewModel) { homeViewModel.messages.collect { snackbar.showSnackbar(it) } }
    // MENU, GAME et ONLINE gèrent eux-mêmes le bouton retour.
    when (screen) {
        Screen.MENU, Screen.GAME, Screen.ONLINE -> Unit
        Screen.RULES -> BackHandler(onBack = toSettings)
        else -> BackHandler(onBack = toMenu)
    }

    Box(Modifier.fillMaxSize()) {
        Crossfade(targetState = screen, label = "screen") { current ->
            when (current) {
                Screen.MENU -> {
                    val tokens by homeViewModel.tokens.collectAsStateWithLifecycle()
                    val requests by homeViewModel.requests.collectAsStateWithLifecycle()
                    MenuScreen(
                        player = player,
                        tokens = tokens,
                        pendingRequests = requests.size,
                        canResume = canResume,
                        onResume = { screen = Screen.GAME },
                        onTraining = { target ->
                            gameViewModel.startNewGame(target)
                            screen = Screen.GAME
                        },
                        onOnline = { screen = Screen.ONLINE },
                        onProfile = { screen = Screen.STATS },
                        onFriends = { screen = Screen.FRIENDS },
                        onSettings = toSettings,
                    )
                }
                Screen.GAME -> {
                    val game by gameViewModel.uiState.collectAsStateWithLifecycle()
                    val bots = game.seats.filterKeys { it != Seat.SOUTH }.mapValues { it.value.name }
                    val avatars = remember(bots, player.avatar) { Avatars.forBots(bots, player.avatar) + (Seat.SOUTH to player.avatar) }
                    CompositionLocalProvider(LocalSeatAvatars provides avatars) { GameRoute(gameViewModel, onMenu = toMenu) }
                }
                Screen.ONLINE -> OnlineRoute(onlineViewModel, onExit = toMenu)
                Screen.SETTINGS -> SettingsScreen(onBack = toMenu, onRules = { screen = Screen.RULES })
                Screen.STATS -> StatsScreen(onBack = toMenu)
                Screen.RULES -> RulesScreen(onBack = toSettings)
                Screen.FRIENDS -> FriendsScreen(homeViewModel, onInvite = { inviting = it }, onBack = toMenu)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
    }

    // Inviter depuis la liste d'amis : on choisit le score, le salon est créé et l'invitation part.
    inviting?.let { friend ->
        TargetScoreDialog(
            onChoose = { target ->
                inviting = null
                onlineViewModel.createRoom(target, friend)
                screen = Screen.ONLINE
            },
            onDismiss = { inviting = null },
        )
    }

    // Invitation reçue : proposée hors partie seulement.
    if (screen != Screen.GAME && screen != Screen.ONLINE) {
        val invites by homeViewModel.invites.collectAsStateWithLifecycle()
        invites.firstOrNull()?.let { invite ->
            AlertDialog(
                onDismissRequest = {},
                title = { Text("${invite.name} vous invite à jouer") },
                text = { Text("Salon ${invite.code.value} · mise : 1 jeton.") },
                confirmButton = {
                    Button(onClick = {
                        homeViewModel.dismissInvite(invite.from)
                        onlineViewModel.joinRoom(invite.code.value)
                        screen = Screen.ONLINE
                    }) { Text("Rejoindre") }
                },
                dismissButton = { TextButton(onClick = { homeViewModel.dismissInvite(invite.from) }) { Text("Refuser") } },
            )
        }
    }
}
