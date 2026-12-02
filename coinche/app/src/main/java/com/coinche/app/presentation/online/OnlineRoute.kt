package com.coinche.app.presentation.online

import com.coinche.app.presentation.components.TableSettings
import com.coinche.app.presentation.components.TableSettingsSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsets
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator as Progress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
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
import androidx.compose.runtime.CompositionLocalProvider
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
import com.coinche.app.presentation.components.LocalSeatAvatars
import com.coinche.app.presentation.game.GameScreen
import com.coinche.app.ui.theme.GlassScreenBrush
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
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val avatars by viewModel.avatars.collectAsStateWithLifecycle()
    val recording by viewModel.recording.collectAsStateWithLifecycle()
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
                onCreate = { viewModel.createRoom(it) },
                onJoin = viewModel::joinRoom,
                onResume = viewModel::resume,
                onBack = onExit,
            )
            is OnlineScreenState.Connecting -> Box(Modifier.fillMaxSize().background(GlassScreenBrush), contentAlignment = Alignment.Center) {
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
                friends = friends,
                onInviteFriend = viewModel::inviteFriend,
            )
            is OnlineScreenState.Game -> {
                CompositionLocalProvider(LocalSeatAvatars provides avatars) { GameScreen(
                    state = s.ui,
                    bubbles = bubbles,
                    shownCards = shownCards,
                    onDeclare = viewModel::onDeclare,
                    snackbar = snackbar,
                    trickDisplayMs = ONLINE_TRICK_DISPLAY_MS,
                    dealAnimationMs = ONLINE_DEAL_ANIMATION_MS,
                    onCardClick = viewModel::onCardClick,
                    onBid = viewModel::onBid,
                    // En ligne, c'est l'arbitre qui lance la donne suivante.
                    onNextRound = {},
                    onNewGame = viewModel::leave,
                    onQuit = { viewModel.leave(); onExit() },
                    onMenu = { confirmLeave = true },
                ) }
                VoiceButton(
                    recording = recording,
                    onStart = viewModel::startVoice,
                    onStop = viewModel::stopVoice,
                    // Au-dessus du bouton Réglages, dont le menu déroulé passe devant.
                    modifier = Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(end = 9.dp, bottom = 12.dp + TableSettingsSize),
                )
                TableSettings(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(end = 14.dp, bottom = 10.dp))
                Surface(
                    // À droite du bouton Menu.
                    modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(start = 200.dp, top = 8.dp),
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

/**
 * Micro « appuyer pour parler » : maintenir pour enregistrer (3 s maximum, l'anneau se remplit),
 * relâcher pour envoyer. La permission micro est demandée au premier appui.
 */
@Composable
private fun VoiceButton(recording: Boolean, onStart: () -> Unit, onStop: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val progress by animateFloatAsState(
        targetValue = if (recording) 1f else 0f,
        animationSpec = if (recording) tween(3_000, easing = LinearEasing) else tween(0),
        label = "voice",
    )
    Box(modifier.size(58.dp), contentAlignment = Alignment.Center) {
        if (recording) Progress(progress = { progress }, color = Color(0xFFE53935), strokeWidth = 4.dp, modifier = Modifier.size(58.dp))
        Surface(
            shape = CircleShape,
            color = if (recording) Color(0xFFE53935) else PanelBg,
            border = BorderStroke(1.5.dp, if (recording) Color.White else Gold),
            modifier = Modifier
                .size(48.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            permission.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            onStart()
                            tryAwaitRelease()
                            onStop()
                        }
                    })
                },
        ) {
            Box(contentAlignment = Alignment.Center) { Text("🎤", fontSize = 22.sp) }
        }
    }
}
