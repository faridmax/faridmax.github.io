package com.coinche.app.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coinche.app.presentation.game.GameRoute
import com.coinche.app.presentation.game.GameViewModel
import com.coinche.app.presentation.menu.MenuScreen
import com.coinche.app.presentation.online.OnlineRoute
import com.coinche.app.presentation.online.OnlineViewModel
import com.coinche.app.presentation.rules.RulesScreen
import com.coinche.app.presentation.settings.SettingsScreen
import com.coinche.app.presentation.stats.StatsScreen
import org.koin.androidx.compose.koinViewModel

enum class Screen { MENU, GAME, ONLINE, SETTINGS, STATS, RULES }

/**
 * Navigation minimale (5 écrans à plat, pas d'arguments) : un état sauvegardé + Crossfade.
 * Le GameViewModel est obtenu ici, à la portée de l'Activity, pour que la partie en cours
 * survive aux allers-retours vers le menu (bouton « Reprendre »).
 */
@Composable
fun CoincheNavHost() {
    var screen by rememberSaveable { mutableStateOf(Screen.MENU) }
    val gameViewModel: GameViewModel = koinViewModel()
    val canResume by gameViewModel.hasGameInProgress.collectAsStateWithLifecycle()
    val toMenu: () -> Unit = { screen = Screen.MENU }

    // Après une mort du processus, on repasse par le menu : la sauvegarde se recharge en
    // arrière-plan et le bouton « Reprendre » apparaît dès qu'elle est prête.
    LaunchedEffect(Unit) {
        if (screen == Screen.GAME && !gameViewModel.hasGameInProgress.value) screen = Screen.MENU
    }
    // MENU, GAME et ONLINE gèrent eux-mêmes le bouton retour.
    if (screen != Screen.MENU && screen != Screen.GAME && screen != Screen.ONLINE) BackHandler(onBack = toMenu)

    Crossfade(targetState = screen, label = "screen") { current ->
        when (current) {
            Screen.MENU -> MenuScreen(
                canResume = canResume,
                onResume = { screen = Screen.GAME },
                onNewGame = { target ->
                    gameViewModel.startNewGame(target)
                    screen = Screen.GAME
                },
                onSettings = { screen = Screen.SETTINGS },
                onStats = { screen = Screen.STATS },
                onRules = { screen = Screen.RULES },
                onOnline = { screen = Screen.ONLINE },
            )
            Screen.GAME -> GameRoute(gameViewModel, onMenu = toMenu)
            Screen.ONLINE -> OnlineRoute(koinViewModel<OnlineViewModel>(), onExit = toMenu)
            Screen.SETTINGS -> SettingsScreen(onBack = toMenu)
            Screen.STATS -> StatsScreen(onBack = toMenu)
            Screen.RULES -> RulesScreen(onBack = toMenu)
        }
    }
}
