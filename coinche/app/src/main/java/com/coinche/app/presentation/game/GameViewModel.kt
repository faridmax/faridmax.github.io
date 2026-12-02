package com.coinche.app.presentation.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coinche.app.di.GameEngineFactory
import com.coinche.app.feedback.GameSound
import com.coinche.app.feedback.Haptic
import com.coinche.app.feedback.SoundPlayer
import com.coinche.domain.ai.BotNames
import com.coinche.domain.ai.CoincheBot
import com.coinche.domain.engine.EngineTiming
import com.coinche.domain.engine.GameEvent
import com.coinche.domain.engine.ReduceResult
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.repository.GameSaveRepository
import com.coinche.domain.repository.SettingsRepository
import com.coinche.domain.repository.StatsRepository
import com.coinche.domain.settings.GameSettings
import com.coinche.domain.stats.PlayerStats
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pont entre le moteur (domaine) et l'UI :
 * - [uiState] : projection de GameState en GameUiState ;
 * - [bubbles] : bulles éphémères (« Belote », « Coinche ! », annonces) issues des GameEvent ;
 * - [messages] : messages ponctuels (refus d'un coup, redistribution) pour le Snackbar ;
 * - [haptics] : vibrations à jouer par l'UI ; les sons sont joués directement ;
 * - sauvegarde la partie en cours (et la restaure au lancement), enregistre les statistiques.
 *
 * Portée : l'Activity (la partie survit aux allers-retours vers le menu).
 */
@OptIn(FlowPreview::class)
class GameViewModel(
    engineFactory: GameEngineFactory,
    private val settingsRepository: SettingsRepository,
    private val statsRepository: StatsRepository,
    private val gameSave: GameSaveRepository,
    private val soundPlayer: SoundPlayer,
) : ViewModel() {

    private val engine = engineFactory.create(viewModelScope)

    val uiState: StateFlow<GameUiState> = engine.state
        .map { it.toUiState() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, engine.state.value.toUiState())

    /** Une partie est-elle en cours (pour le bouton « Reprendre » du menu) ? */
    val hasGameInProgress: StateFlow<Boolean> = engine.state
        .map { it.isInProgress() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val settings: StateFlow<GameSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, GameSettings())

    private val _timing = MutableStateFlow(EngineTiming())
    /** Durées courantes, pour caler les animations Compose sur le moteur. */
    val timing: StateFlow<EngineTiming> = _timing.asStateFlow()

    private val _bubbles = MutableStateFlow<Map<Seat, String>>(emptyMap())
    val bubbles: StateFlow<Map<Seat, String>> = _bubbles.asStateFlow()

    /** Cartes montrées par un joueur qui vient d'annoncer (affichées sous sa bulle). */
    private val _shownCards = MutableStateFlow<Map<Seat, List<Card>>>(emptyMap())
    val shownCards: StateFlow<Map<Seat, List<Card>>> = _shownCards.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _haptics = MutableSharedFlow<Haptic>(extraBufferCapacity = 8)
    val haptics: SharedFlow<Haptic> = _haptics.asSharedFlow()

    init {
        viewModelScope.launch { engine.events.collect(::onEvent) }
        viewModelScope.launch { restoreSavedGame() }
        // Sauvegarde après chaque coup (regroupée pour éviter une écriture par animation).
        viewModelScope.launch { engine.state.drop(1).debounce(400).collect { persist(it) } }
        // Petite vibration quand c'est à vous de parler ou de jouer.
        viewModelScope.launch {
            engine.state
                .map { it.isHumanTurn && (it.phase == GamePhase.Bidding || it.phase == GamePhase.Playing) }
                .distinctUntilChanged()
                .filter { it }
                .collect { haptic(Haptic.TICK) }
        }
    }

    /**
     * Démarre une partie avec les réglages actuels (nom, règles, niveau des bots, vitesse).
     * [targetScore] : score à atteindre choisi avant la partie (mémorisé dans les réglages) ;
     * null = même score que la partie précédente (bouton « Nouvelle partie » en fin de partie).
     */
    fun startNewGame(targetScore: Int? = null) {
        viewModelScope.launch {
            val target = targetScore ?: engine.state.value.rules.targetScore
            settingsRepository.update { it.copy(rules = it.rules.copy(targetScore = target)) }
            val s = settingsRepository.settings.first()
            _timing.value = s.speed.timing
            _bubbles.value = emptyMap()
            engine.newGame(
                humanName = s.playerName,
                rules = s.rules,
                bots = CoincheBot.table(s.botLevel),
                timing = s.speed.timing,
                botNames = listOf(Seat.WEST, Seat.NORTH, Seat.EAST).zip(BotNames.pick(3, taken = listOf(s.playerName))).toMap(),
            )
        }
    }

    /** L'écran de jeu est visible et au premier plan : les bots peuvent jouer. */
    fun onGameVisible() = engine.setPaused(false)

    /** Écran quitté ou application en arrière-plan : pause et sauvegarde immédiate. */
    fun onGameHidden() {
        engine.setPaused(true)
        viewModelScope.launch { persist(engine.state.value) }
    }

    fun onCardClick(card: Card) = report(engine.playCard(card))

    /** Bouton « Annoncer » du premier pli. */
    fun onDeclare() = report(engine.declareAnnouncements())

    fun onBid(action: BidAction) = report(engine.placeBid(action))

    fun onNextRound() {
        if (engine.state.value.phase is GamePhase.RoundOver) report(engine.nextRound())
    }

    override fun onCleared() {
        engine.stop()
    }

    // ------------------------------------------------------------------------------- Sauvegarde

    private suspend fun restoreSavedGame() {
        val saved = gameSave.load() ?: return
        if (engine.state.value.phase != GamePhase.NotStarted) return // une partie a déjà été lancée
        val s = settingsRepository.settings.first()
        _timing.value = s.speed.timing
        engine.setPaused(true) // reprise uniquement quand l'écran de jeu s'affiche
        engine.restore(saved, bots = CoincheBot.table(s.botLevel), timing = s.speed.timing)
    }

    private suspend fun persist(state: GameState) {
        when {
            state.isInProgress() -> gameSave.save(state)
            state.phase is GamePhase.GameOver -> gameSave.clear()
            else -> Unit
        }
    }

    private fun GameState.isInProgress(): Boolean =
        phase != GamePhase.NotStarted && phase !is GamePhase.GameOver

    // ------------------------------------------------------------------------------- Événements

    private fun report(result: ReduceResult) {
        if (result is ReduceResult.Invalid) {
            _messages.tryEmit(result.reason)
            haptic(Haptic.HEAVY)
        }
    }

    private fun onEvent(event: GameEvent) {
        val human = humanSeat()
        when (event) {
            is GameEvent.BidPlaced -> when (event.bid.action) {
                BidAction.Coinche -> {
                    showBubble(event.bid.seat, "Coinche !")
                    sound(GameSound.COINCHE)
                    haptic(Haptic.HEAVY)
                }
                BidAction.Surcoinche -> {
                    showBubble(event.bid.seat, "Surcoinche !")
                    sound(GameSound.COINCHE)
                    haptic(Haptic.HEAVY)
                }
                else -> Unit // les enchères classiques sont affichées via SeatUi.lastBid
            }
            GameEvent.AllPassed -> _messages.tryEmit("Tout le monde passe : on redistribue.")
            is GameEvent.AnnouncementsDeclared -> {
                val list = event.announcements
                val text = list.joinToString(" + ") { it.displayLabel } + " · ${list.sumOf { it.points }}"
                showBubble(event.seat, text, ANNOUNCE_SHOW_MS)
                showCards(event.seat, list.flatMap { it.cards }.distinct(), ANNOUNCE_SHOW_MS)
                sound(GameSound.BELOTE)
            }
            is GameEvent.AnnouncementsForfeited -> if (event.seat == human) {
                _messages.tryEmit("Annonce non déclarée avant de jouer : ${event.announcements.joinToString { it.displayLabel }} perdue.")
            }
            is GameEvent.AnnouncementsCompared -> {
                val winner = event.winner
                val text = when (winner) {
                    null -> "Annonces à égalité : personne ne marque."
                    human.team -> "Meilleure annonce : Nous marquons ${event.points[winner]} points."
                    else -> "Meilleure annonce : Eux marquent ${event.points[winner]} points."
                }
                _messages.tryEmit(text)
            }
            is GameEvent.CardPlayed -> {
                sound(GameSound.CARD)
                if (event.seat == human) haptic(Haptic.CONFIRM)
            }
            is GameEvent.BeloteSaid -> {
                showBubble(event.seat, if (event.isRebelote) "Rebelote !" else "Belote !")
                sound(GameSound.BELOTE)
            }
            is GameEvent.TrickWon -> sound(GameSound.TRICK)
            is GameEvent.RoundEnded -> {
                val r = event.result
                val weWon = (r.contract.takerTeam == human.team) == r.contractMade
                sound(if (weWon) GameSound.SUCCESS else GameSound.FAILURE)
                recordStats { it.withRound(r, human) }
            }
            is GameEvent.GameEnded -> {
                val won = event.winner == human.team
                if (won) haptic(Haptic.CONFIRM)
                recordStats { it.withGame(won) }
            }
            else -> Unit
        }
    }

    private fun humanSeat(): Seat = engine.state.value.humanSeat ?: Seat.SOUTH

    private fun sound(sound: GameSound) {
        if (settings.value.soundEnabled) soundPlayer.play(sound)
    }

    private fun haptic(haptic: Haptic) {
        if (settings.value.hapticsEnabled) _haptics.tryEmit(haptic)
    }

    private fun recordStats(transform: (PlayerStats) -> PlayerStats) {
        viewModelScope.launch { statsRepository.update(transform) }
    }

    private fun showBubble(seat: Seat, text: String, durationMs: Long = 1_600) {
        _bubbles.update { it + (seat to text) }
        viewModelScope.launch {
            delay(durationMs)
            _bubbles.update { current -> if (current[seat] == text) current - seat else current }
        }
    }

    private fun showCards(seat: Seat, cards: List<Card>, durationMs: Long) {
        _shownCards.update { it + (seat to cards) }
        viewModelScope.launch {
            delay(durationMs)
            _shownCards.update { current -> if (current[seat] == cards) current - seat else current }
        }
    }

    private companion object {
        /** Durée d'affichage d'une annonce (bulle + cartes montrées). */
        const val ANNOUNCE_SHOW_MS = 4_000L
    }
}
