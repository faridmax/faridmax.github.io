package com.coinche.domain.engine

import com.coinche.domain.ai.BotStrategy
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.rules.GameRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Temporisations, alignées sur les durées d'animation de l'UI. */
data class EngineTiming(
    val botBidDelayMs: Long = 700,
    val botPlayDelayMs: Long = 600,
    val trickDisplayMs: Long = 1_200,
    val redealDelayMs: Long = 1_500,
    /** Durée de l'animation de distribution : personne ne parle avant qu'elle soit finie. */
    val dealAnimationMs: Long = 4_200,
)

/**
 * Orchestrateur : détient l'état ([state]), applique les actions via le [GameReducer] pur
 * et fait jouer automatiquement les bots et les transitions temporisées.
 *
 * - Les actions humaines passent par [placeBid] / [playCard] / [nextRound] et renvoient le résultat
 *   (l'UI peut afficher la raison d'un refus).
 * - Une coroutine unique observe l'état avec `collectLatest` : à chaque nouvel état elle annule
 *   l'étape automatique en cours et planifie la suivante (tour d'un bot, ramassage du pli, redistribution).
 *
 * [scope] est typiquement le `viewModelScope`.
 */
class GameEngine(
    private val scope: CoroutineScope,
    bots: Map<Seat, BotStrategy>,
    private val dealer: Dealer = Dealer(),
    timing: EngineTiming = EngineTiming(),
) {
    private val lock = Any()

    // Remplaçables à chaque nouvelle partie (niveau des bots, vitesse choisis dans les réglages).
    @Volatile private var bots: Map<Seat, BotStrategy> = bots
    @Volatile private var timing: EngineTiming = timing

    private val _state = MutableStateFlow(GameState.initial())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private var automation: Job? = null

    /** En pause (écran quitté, application en arrière-plan), les bots et les temporisations s'arrêtent. */
    private val paused = MutableStateFlow(false)

    fun setPaused(value: Boolean) {
        paused.value = value
    }

    /** Reprend une partie sauvegardée. Les bots étant sans état, la reprise est exacte. */
    fun restore(
        saved: GameState,
        bots: Map<Seat, BotStrategy> = this.bots,
        timing: EngineTiming = this.timing,
    ) {
        this.bots = bots
        this.timing = timing
        synchronized(lock) { _state.value = saved }
        startAutomation()
    }

    fun newGame(
        humanName: String = "Vous",
        rules: GameRules = GameRules(),
        bots: Map<Seat, BotStrategy> = this.bots,
        timing: EngineTiming = this.timing,
        botNames: Map<Seat, String> = emptyMap(),
    ) {
        this.bots = bots
        this.timing = timing
        synchronized(lock) { _state.value = GameState.initial(humanName, rules, botNames) }
        startAutomation()
        dispatch(GameAction.StartRound(dealer.newDeck()))
    }

    fun placeBid(action: BidAction): ReduceResult =
        dispatch(GameAction.PlaceBid(humanSeat(), action))

    fun playCard(card: Card): ReduceResult =
        dispatch(GameAction.PlayCard(humanSeat(), card))

    /** Le joueur montre ses annonces (premier pli, avant de jouer sa carte). */
    fun declareAnnouncements(): ReduceResult =
        dispatch(GameAction.DeclareAnnouncements(humanSeat()))

    /** Passe à la donne suivante depuis l'écran de résultat. */
    fun nextRound(): ReduceResult = dispatch(GameAction.StartRound(dealer.newDeck()))

    fun stop() {
        automation?.cancel()
        automation = null
    }

    /** Point d'entrée unique et thread-safe vers la machine à états. */
    fun dispatch(action: GameAction): ReduceResult = synchronized(lock) {
        val result = GameReducer.reduce(_state.value, action)
        if (result is ReduceResult.Success) {
            _state.value = result.state
            result.events.forEach { _events.tryEmit(it) }
        }
        result
    }

    private fun humanSeat(): Seat = checkNotNull(_state.value.humanSeat) { "Aucun joueur humain" }

    private fun startAutomation() {
        if (automation?.isActive == true) return
        automation = scope.launch {
            combine(state, paused) { s, isPaused -> s to isPaused }
                .collectLatest { (s, isPaused) -> if (!isPaused) automaticStep(s) }
        }
    }

    private suspend fun automaticStep(s: GameState) {
        when (s.phase) {
            GamePhase.Bidding -> if (!s.isHumanTurn) {
                // Première parole de la donne : on laisse l'UI distribuer les cartes.
                if (s.bidding?.bids.isNullOrEmpty()) delay(timing.dealAnimationMs)
                delay(timing.botBidDelayMs)
                val action = bot(s.currentSeat).chooseBid(s.viewFor(s.currentSeat))
                dispatchOrFail(GameAction.PlaceBid(s.currentSeat, action))
            }
            GamePhase.Playing -> if (!s.isHumanTurn) {
                delay(timing.botPlayDelayMs)
                val card = bot(s.currentSeat).chooseCard(s.viewFor(s.currentSeat))
                dispatchOrFail(GameAction.PlayCard(s.currentSeat, card))
            }
            is GamePhase.TrickCompleted -> {
                delay(timing.trickDisplayMs)
                dispatch(GameAction.CollectTrick)
            }
            GamePhase.Redeal -> {
                delay(timing.redealDelayMs)
                dispatch(GameAction.StartRound(dealer.newDeck()))
            }
            // NotStarted, RoundOver, GameOver : on attend une action de l'utilisateur.
            else -> Unit
        }
    }

    private fun bot(seat: Seat): BotStrategy =
        bots[seat] ?: error("Aucun bot configuré pour ${seat.label}")

    /** Un bot qui propose un coup illégal est un bug : on échoue bruyamment. */
    private fun dispatchOrFail(action: GameAction) {
        val result = dispatch(action)
        if (result is ReduceResult.Invalid) {
            error("Action de bot refusée : $action → ${result.reason}")
        }
    }
}
