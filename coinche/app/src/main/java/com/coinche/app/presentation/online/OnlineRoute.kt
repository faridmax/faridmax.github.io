package com.coinche.app.presentation.online

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coinche.app.feedback.HapticEffect
import com.coinche.app.presentation.game.GameScreen
import com.coinche.app.ui.theme.FeltBrush
import com.coinche.app.ui.theme.Gold
import com.coinche.app.ui.theme.PanelBg

/** Durées de l'arbitre en ligne (RefereeTiming côté serveur) : les animations s'y calent. */
private const val ONLINE_TRICK_DISPLAY_MS = 1_500L
private const val ONLINE_DEAL_ANIMATION_MS = 4_200L

/** Mode en ligne : accueil → salle d'attente → table (l'écran de jeu existant, table pivotée). */
@Composable
fun OnlineRoute(viewModel: OnlineViewModel, onExit: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val bubbles by viewModel.bubbles.collectAsStateWithLifecycle()
    val shownCards by viewModel.shownCards.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmLeave by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.openHome()
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }
    HapticEffect(viewModel.haptics)

    BackHandler {
        when (state) {
            is OnlineScreenState.Home -> onExit()
            is OnlineScreenState.Game -> confirmLeave = true
            else -> viewModel.leave()
        }
    }

    Box(Modifier.fillMaxSize()) {
        when (val s = state) {
            is OnlineScreenState.Home -> OnlineHomeScreen(
                state = s,
                onCreate = viewModel::createRoom,
                onJoin = viewModel::joinRoom,
                onResume = viewModel::resume,
                onBack = onExit,
            )
            is OnlineScreenState.Connecting -> Box(Modifier.fillMaxSize().background(FeltBrush), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = Gold)
                    Text("Connexion au salon ${s.code.value}…", color = Color.White)
                }
            }
            is OnlineScreenState.Lobby -> LobbyScreen(
                lobby = s.lobby,
                onSelectSeat = viewModel::selectSeat,
                onStart = viewModel::startGame,
                onLeave = viewModel::leave,
            )
            is OnlineScreenState.Game -> {
                GameScreen(
                    state = s.ui,
                    bubbles = bubbles,
                    shownCards = shownCards,
                    onDeclare = viewModel::onDeclare,
                    snackbar = snackbar,
                    trickDisplayMs = ONLINE_TRICK_DISPLAY_MS,
                    dealAnimationMs = ONLINE_DEAL_ANIMATION_MS,
                    onCardClick = viewModel::onCardClick,
                    onBid = viewModel::onBid,
                    // En ligne, la donne suivante démarre seule (arbitre) : le bouton ferme simplement le bilan.
                    onNextRound = {},
                    onNewGame = viewModel::leave,
                    onMenu = { confirmLeave = true },
                )
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                    shape = RoundedCornerShape(50),
                    color = PanelBg,
                    contentColor = Color.White,
                ) {
                    Text(
                        (if (s.spectator) "Spectateur · " else "En ligne · ") + s.code.value,
                        fontSize = 12.sp, color = Gold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (state !is OnlineScreenState.Game) {
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Quitter la partie en ligne ?") },
            text = { Text("Un bot jouera à votre place. Vous pourrez revenir avec le code du salon.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    viewModel.leave()
                }) { Text("Quitter") }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Rester") } },
        )
    }
}
