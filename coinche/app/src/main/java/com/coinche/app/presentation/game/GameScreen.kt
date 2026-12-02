package com.coinche.app.presentation.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coinche.app.feedback.HapticEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.setValue
import com.coinche.app.presentation.components.AnnouncementOffer
import com.coinche.app.presentation.components.ResultCelebration
import com.coinche.app.presentation.components.SpeechBubble
import com.coinche.app.presentation.components.PlayingCard
import com.coinche.app.presentation.components.BiddingPanel
import com.coinche.app.presentation.components.DealFlights
import com.coinche.app.presentation.components.DealSequence
import com.coinche.app.presentation.components.HandView
import com.coinche.app.presentation.components.LastTrickPanel
import com.coinche.app.presentation.components.OpponentBacks
import com.coinche.app.presentation.components.PlayerSeatView
import com.coinche.app.presentation.components.RoundResultDialog
import com.coinche.app.presentation.components.ScorePanel
import com.coinche.app.presentation.components.TableSettings
import com.coinche.app.presentation.components.TrickArea
import com.coinche.app.ui.theme.FeltBrush
import com.coinche.app.ui.theme.PanelBg
import com.coinche.app.ui.theme.PanelBorder
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.Seat
import kotlinx.coroutines.delay

/** [viewModel] est fourni par la navigation (portée Activity) pour que la partie survive au menu. */
@Composable
fun GameRoute(viewModel: GameViewModel, onMenu: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bubbles by viewModel.bubbles.collectAsStateWithLifecycle()
    val shownCards by viewModel.shownCards.collectAsStateWithLifecycle()
    val timing by viewModel.timing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }
    HapticEffect(viewModel.haptics)
    // Les bots ne jouent que si la table est visible ; sortie d'écran ou arrière-plan = pause + sauvegarde.
    LifecycleResumeEffect(viewModel) {
        viewModel.onGameVisible()
        onPauseOrDispose { viewModel.onGameHidden() }
    }
    BackHandler(onBack = onMenu)

    Box(Modifier.fillMaxSize()) {
        GameScreen(
            state = state,
            bubbles = bubbles,
            shownCards = shownCards,
            onDeclare = viewModel::onDeclare,
            snackbar = snackbar,
            trickDisplayMs = timing.trickDisplayMs,
            dealAnimationMs = timing.dealAnimationMs,
            onCardClick = viewModel::onCardClick,
            onBid = viewModel::onBid,
            onNextRound = viewModel::onNextRound,
            onNewGame = { viewModel.startNewGame() },
            onQuit = onMenu,
            onMenu = onMenu,
        )
        // Même coin que « Réglages » sur l'accueil.
        TableSettings(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(end = 14.dp, bottom = 10.dp))
    }
}

/** Durée de « Je commence » après la distribution, si le joueur réfléchit. */
private const val STARTER_BUBBLE_MS = 2_500L

/**
 * Table en paysage :
 *
 *   ┌[dernier pli]          (dos)  Nord              [score]┐
 *   │(dos)                                             (dos)│
 *   │Ouest            ┌──── tapis / pli ────┐          Est  │
 *   │[⌂]              └─────────────────────┘               │
 *   │Vous [80 ♥]          ╭ main en éventail ╮              │
 *   └──────────────────────(sort de l'écran)────────────────┘
 */
@Composable
fun GameScreen(
    state: GameUiState,
    bubbles: Map<Seat, String>,
    shownCards: Map<Seat, List<Card>>,
    onDeclare: () -> Unit,
    snackbar: SnackbarHostState,
    trickDisplayMs: Long,
    dealAnimationMs: Long,
    onCardClick: (Card) -> Unit,
    onBid: (BidAction) -> Unit,
    onNextRound: () -> Unit,
    onNewGame: () -> Unit,
    /** « Quitter » du bilan de fin de partie. */
    onQuit: () -> Unit,
    onMenu: () -> Unit,
) {
    // --- Distribution animée à chaque nouvelle donne (le moteur attend dealAnimationMs) ---
    val deal = remember(state.roundNumber) {
        Animatable(if (state.isFreshDeal) 0f else DealSequence.TOTAL)
    }
    LaunchedEffect(state.roundNumber) {
        if (state.isFreshDeal) {
            deal.animateTo(DealSequence.TOTAL, tween(dealAnimationMs.toInt(), easing = LinearEasing))
        } else {
            deal.snapTo(DealSequence.TOTAL)
        }
    }
    val progress = deal.value
    val dealing = progress < DealSequence.TOTAL
    // « Je commence » : sur le joueur qui ouvre, de la fin de la distribution à sa première enchère.
    var starterShown by remember(state.roundNumber) { mutableStateOf(false) }
    LaunchedEffect(state.roundNumber, dealing) {
        if (!dealing) {
            delay(STARTER_BUBBLE_MS)
            starterShown = true
        }
    }
    val announceStarter = state.isFreshDeal && !starterShown && progress >= DealSequence.TOTAL * 0.6f
    val shownBubbles = if (announceStarter) bubbles + (state.dealer.next() to "Je commence") else bubbles
    val dealOrder = remember(state.dealer) { DealSequence.order(state.dealer) }
    fun dealtCards(seat: Seat, actual: Int): Int =
        if (dealing) DealSequence.dealtCount(dealOrder, seat, progress).coerceAtMost(actual) else actual

    Box(
        Modifier
            .fillMaxSize()
            .background(FeltBrush)
            .windowInsetsPadding(WindowInsets.displayCutout),
    ) {
        // --- Mains adverses, à moitié hors champ ---
        state.seats[Seat.NORTH]?.let {
            OpponentBacks(dealtCards(Seat.NORTH, it.cardCount), rotation = 180f, modifier = Modifier.align(Alignment.TopCenter).offset(y = (-30).dp))
        }
        state.seats[Seat.WEST]?.let {
            OpponentBacks(
                dealtCards(Seat.WEST, it.cardCount), rotation = 90f, cardWidth = 32.dp,
                modifier = Modifier.align(Alignment.CenterStart).offset(x = (-66).dp, y = (-24).dp),
            )
        }
        state.seats[Seat.EAST]?.let {
            OpponentBacks(
                dealtCards(Seat.EAST, it.cardCount), rotation = -90f, cardWidth = 32.dp,
                modifier = Modifier.align(Alignment.CenterEnd).offset(x = 66.dp, y = (-24).dp),
            )
        }

        // --- Tapis et pli ---
        TrickArea(
            plays = state.trick,
            winner = state.trickWinner,
            trumpSuit = state.trumpSuit,
            trickDisplayMs = trickDisplayMs,
            modifier = Modifier.align(Alignment.Center).offset(y = (-8).dp),
        )

        // --- Joueurs ---
        state.seats[Seat.NORTH]?.let { north ->
            PlayerSeatView(
                north, bubble = null, contract = state.contract, showBubble = false,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 30.dp),
            )
            // Bulle et cartes d'annonce de Nord : à GAUCHE de son avatar, sur la même ligne,
            // pour ne plus empiéter sur le tapis. La boîte est calée à droite contre l'avatar.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 34.dp)
                    .offset(x = (-200).dp)
                    .width(270.dp),
                contentAlignment = Alignment.TopEnd,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    shownCards[Seat.NORTH]?.let { cards ->
                        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
                            cards.forEach { c -> PlayingCard(c, width = 32.dp, compact = true) }
                        }
                    }
                    SpeechBubble(shownBubbles[Seat.NORTH] ?: north.lastBid)
                }
            }
        }
        state.seats[Seat.WEST]?.let {
            PlayerSeatView(
                it, shownBubbles[Seat.WEST], state.contract,
                Modifier.align(Alignment.CenterStart).padding(start = 12.dp).offset(y = 36.dp),
                shownCards = shownCards[Seat.WEST].orEmpty(),
            )
        }
        state.seats[Seat.EAST]?.let {
            PlayerSeatView(
                it, shownBubbles[Seat.EAST], state.contract,
                Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).offset(y = 36.dp),
                shownCards = shownCards[Seat.EAST].orEmpty(),
            )
        }
        state.seats[Seat.SOUTH]?.let {
            PlayerSeatView(
                it, shownBubbles[Seat.SOUTH], state.contract,
                Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 10.dp),
                shownCards = shownCards[Seat.SOUTH].orEmpty(),
            )
        }

        // --- Panneaux d'information ---
        LastTrickPanel(state.lastTrick, Modifier.align(Alignment.TopStart).padding(8.dp))
        ScorePanel(
            scores = state.scores,
            roundPoints = state.roundPoints,
            targetScore = state.targetScore,
            contract = state.contract,
            takerName = state.contract?.let { state.seats[it.taker]?.name },
            announcementPoints = state.announcementPoints,
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
        )

        // --- Bouton menu ---
        Surface(
            onClick = onMenu,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 150.dp, top = 8.dp).size(42.dp),
            shape = CircleShape,
            color = PanelBg,
            border = BorderStroke(1.dp, PanelBorder),
            contentColor = Color.White,
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Home, contentDescription = "Menu") }
        }

        // --- Main du joueur ---
        HandView(
            cards = state.hand,
            isMyTurnToPlay = state.isMyTurnToPlay,
            onCardClick = onCardClick,
            visibleCount = dealtCards(Seat.SOUTH, state.hand.size),
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // --- Annonce disponible (premier pli, avant de jouer sa carte) ---
        val lastOffer = remember { mutableStateOf(state.declarable) }
        if (state.declarable.isNotEmpty()) lastOffer.value = state.declarable
        AnimatedVisibility(
            visible = state.declarable.isNotEmpty(),
            enter = scaleIn(initialScale = 0.8f) + fadeIn(),
            exit = scaleOut(targetScale = 0.8f) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 134.dp),
        ) {
            AnnouncementOffer(lastOffer.value, onDeclare)
        }

        // --- Cartes en vol pendant la distribution ---
        if (dealing) DealFlights(progress, state.dealer)

        // --- Enchères (sur le tapis, la main reste visible) — après la distribution ---
        val lastPanel = remember { mutableStateOf(state.bidPanel) }
        if (state.bidPanel != null) lastPanel.value = state.bidPanel
        AnimatedVisibility(
            visible = state.bidPanel != null && !dealing,
            enter = scaleIn(initialScale = 0.9f) + fadeIn(),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(),
            modifier = Modifier.align(Alignment.Center).offset(y = (-14).dp),
        ) {
            lastPanel.value?.let { BiddingPanel(it, onBid, seatName = { s -> state.seats[s]?.name ?: s.label }) }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).padding(top = 96.dp))

        // Fin de donne : animation (gagné / perdu / capot / partie), puis le bilan détaillé.
        state.roundResult?.let { result ->
            var celebrated by remember(result) { mutableStateOf(false) }
            if (!celebrated) {
                ResultCelebration(result, state.gameWinner, onFinished = { celebrated = true })
            } else {
                RoundResultDialog(
                    result = result,
                    totalScores = state.scores,
                    gameWinner = state.gameWinner,
                    onNextRound = onNextRound,
                    onNewGame = onNewGame,
                    onQuit = onQuit,
                    seatName = { s -> state.seats[s]?.name ?: s.label },
                )
            }
        }
    }
}
