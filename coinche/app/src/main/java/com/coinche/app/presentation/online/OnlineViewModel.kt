package com.coinche.app.presentation.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coinche.app.feedback.GameSound
import com.coinche.app.feedback.Haptic
import com.coinche.app.feedback.MusicPlayer
import com.coinche.app.feedback.SoundPlayer
import com.coinche.app.feedback.VoicePlayer
import com.coinche.app.feedback.VoiceRecorder
import com.coinche.domain.multiplayer.VoiceMessage
import com.coinche.app.presentation.game.GameUiState
import com.coinche.app.presentation.game.toUiState
import com.coinche.domain.engine.GameEvent
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.GameState
import com.coinche.domain.model.PlayerType
import com.coinche.domain.model.Seat
import com.coinche.domain.multiplayer.MultiplayerError
import com.coinche.domain.multiplayer.MultiplayerRepository
import com.coinche.domain.multiplayer.Room
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomState
import com.coinche.domain.repository.SettingsRepository
import com.coinche.domain.settings.GameSettings
import com.coinche.protocol.mapper.SeatRotation
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ce qu'affiche le mode en ligne. */
sealed interface OnlineScreenState {
    /** Accueil : créer un salon, rejoindre avec un code, reprendre le dernier salon. */
    data class Home(val busy: Boolean = false, val lastRoom: RoomCode? = null) : OnlineScreenState

    data class Connecting(val code: RoomCode) : OnlineScreenState

    /** Salle d'attente. */
    data class Lobby(val lobby: RoomState.Lobby, val busy: Boolean = false) : OnlineScreenState

    /** Partie : la table PIVOTÉE (le joueur local en bas), prête pour l'écran de jeu existant. */
    data class Game(val code: RoomCode, val room: Room, val ui: GameUiState, val spectator: Boolean) : OnlineScreenState
}

/**
 * Pilote du mode en ligne : suit le salon en temps réel ([MultiplayerRepository.observeRoomState]),
 * fait pivoter la table, transforme les événements de l'arbitre en bulles / sons / vibrations,
 * et transmet les actions du joueur. Aucune règle n'est appliquée ici : l'arbitre décide.
 */
class OnlineViewModel(
    private val repository: MultiplayerRepository,
    private val settingsRepository: SettingsRepository,
    private val soundPlayer: SoundPlayer,
    private val voiceRecorder: VoiceRecorder,
    private val voicePlayer: VoicePlayer,
    private val music: MusicPlayer,
) : ViewModel() {

    private val _state = MutableStateFlow<OnlineScreenState>(OnlineScreenState.Home())
    val state: StateFlow<OnlineScreenState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _haptics = MutableSharedFlow<Haptic>(extraBufferCapacity = 8)
    val haptics: SharedFlow<Haptic> = _haptics.asSharedFlow()

    private val _bubbles = MutableStateFlow<Map<Seat, String>>(emptyMap())
    val bubbles: StateFlow<Map<Seat, String>> = _bubbles.asStateFlow()

    private val _shownCards = MutableStateFlow<Map<Seat, List<Card>>>(emptyMap())
    val shownCards: StateFlow<Map<Seat, List<Card>>> = _shownCards.asStateFlow()

    /** Enregistrement d'un message vocal en cours (bouton micro maintenu). */
    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording.asStateFlow()

    private val settings: StateFlow<GameSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, GameSettings())

    private var observeJob: Job? = null
    private var voiceJob: Job? = null
    private var recordTimeout: Job? = null
    private var currentRoom: Room? = null
    private var code: RoomCode? = null
    private var rotation: SeatRotation = SeatRotation(Seat.SOUTH)
    private var lastVersion = -1L
    private var lastRejectionVersion = -1L
    private var wasMyTurn = false

    /** Affichage de l'accueil (rafraîchit « reprendre le dernier salon »). */
    fun openHome() {
        if (_state.value !is OnlineScreenState.Home) return
        viewModelScope.launch {
            val last = repository.lastRoom()
            _state.update { (it as? OnlineScreenState.Home)?.copy(lastRoom = last) ?: it }
        }
    }

    // ==================================================================================== Salon

    /** Crée un salon ; [targetScore] est choisi juste avant (et mémorisé dans les réglages). */
    fun createRoom(targetScore: Int) = homeAction { name ->
        settingsRepository.update { it.copy(rules = it.rules.copy(targetScore = targetScore)) }
        repository.createRoom(name, settings.value.rules.copy(targetScore = targetScore)).map { it }
    }

    fun joinRoom(input: String) {
        val parsed = RoomCode.parse(input)
        if (parsed == null) {
            _messages.tryEmit("Le code doit faire 6 lettres ou chiffres (ex. COIN42)")
            return
        }
        homeAction { name -> repository.joinRoom(parsed, name).map { parsed } }
    }

    fun resume() {
        val last = (_state.value as? OnlineScreenState.Home)?.lastRoom ?: return
        homeAction { name -> repository.joinRoom(last, name).map { last } }
    }

    private fun homeAction(block: suspend (String) -> Result<RoomCode>) {
        if ((_state.value as? OnlineScreenState.Home)?.busy == true) return
        _state.update { (it as? OnlineScreenState.Home)?.copy(busy = true) ?: it }
        viewModelScope.launch {
            val name = settingsRepository.settings.first().playerName
            block(name)
                .onSuccess { enterRoom(it) }
                .onFailure {
                    report(it)
                    _state.update { s -> (s as? OnlineScreenState.Home)?.copy(busy = false) ?: s }
                }
        }
    }

    fun selectSeat(seat: Seat?) = roomAction { repository.selectSeat(it, seat) }

    fun startGame(fillWithBots: Boolean) = roomAction { repository.startGame(it, fillWithBots) }

    /** Quitte le salon (en partie : un bot prend la place, on pourra la reprendre). */
    fun leave() {
        val current = code
        observeJob?.cancel()
        observeJob = null
        stopVoiceChannel()
        code = null
        _bubbles.value = emptyMap()
        _shownCards.value = emptyMap()
        _state.value = OnlineScreenState.Home()
        if (current != null) viewModelScope.launch { repository.leaveRoom(current) }
        openHome()
    }

    // ==================================================================================== Partie

    fun onBid(action: BidAction) = roomAction { repository.placeBid(it, action) }

    fun onCardClick(card: Card) = roomAction { repository.playCard(it, card) }

    fun onDeclare() = roomAction { repository.declareAnnouncements(it) }

    private fun roomAction(block: suspend (RoomCode) -> Result<Unit>) {
        val current = code ?: return
        viewModelScope.launch { block(current).onFailure(::report) }
    }

    // ==================================================================================== Temps réel

    private fun enterRoom(target: RoomCode) {
        observeJob?.cancel()
        code = target
        lastVersion = -1
        lastRejectionVersion = -1
        _state.value = OnlineScreenState.Connecting(target)
        observeJob = viewModelScope.launch {
            repository.observeRoomState(target).collect { onRoomState(target, it) }
        }
        voiceJob?.cancel()
        voiceJob = viewModelScope.launch {
            repository.observeVoice(target).collect(::onVoice)
        }
    }

    private fun onRoomState(target: RoomCode, room: RoomState) {
        when (room) {
            RoomState.Connecting -> _state.value = OnlineScreenState.Connecting(target)
            is RoomState.Lobby -> _state.value = OnlineScreenState.Lobby(room)
            is RoomState.InGame -> {
                showGame(target, room.room, room.mySeat, room.game, room.stateVersion, room.lastEvents)
                val rejection = room.rejection
                if (rejection != null && room.stateVersion != lastRejectionVersion) {
                    lastRejectionVersion = room.stateVersion
                    _messages.tryEmit(rejection)
                    haptic(Haptic.HEAVY)
                }
            }
            // Fin de partie : on garde la table (le bilan et l'animation de victoire / défaite s'affichent).
            is RoomState.Finished -> {
                val mySeat = repository.currentPlayer?.let { room.room.seatOf(it) }
                showGame(target, room.room, mySeat, room.game, lastVersion, emptyList())
            }
            is RoomState.Closed -> {
                report(room.reason)
                observeJob?.cancel()
                stopVoiceChannel()
                code = null
                _state.value = OnlineScreenState.Home()
                openHome()
            }
        }
    }

    private fun showGame(
        target: RoomCode,
        room: Room,
        mySeat: Seat?,
        game: GameState,
        version: Long,
        events: List<GameEvent>,
    ) {
        currentRoom = room
        rotation = SeatRotation(mySeat ?: Seat.SOUTH)
        val view = rotation.state(game).let(::withLabels)
        // Les événements ne sont joués qu'une fois par version d'état (bulles, sons).
        if (version != lastVersion && lastVersion >= 0) events.map(rotation::event).forEach(::onEvent)
        lastVersion = version

        val ui = view.toUiState()
        val myTurn = ui.isMyTurnToPlay || ui.bidPanel != null
        if (myTurn && !wasMyTurn) haptic(Haptic.TICK)
        wasMyTurn = myTurn
        _state.value = OnlineScreenState.Game(target, room, ui, spectator = mySeat == null)
    }

    /** Un humain déconnecté (remplacé par un bot) est signalé à côté de son nom. */
    private fun withLabels(g: GameState): GameState = g.copy(
        players = g.players.mapValues { (_, p) ->
            if (p.type == PlayerType.BOT && !p.name.startsWith("Bot")) p.copy(name = "${p.name} (bot)") else p
        },
    )

    private fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.BidPlaced -> when (event.bid.action) {
                BidAction.Coinche -> bubble(event.bid.seat, "Coinche !").also { sound(GameSound.COINCHE) }
                BidAction.Surcoinche -> bubble(event.bid.seat, "Surcoinche !").also { sound(GameSound.COINCHE) }
                else -> Unit
            }
            GameEvent.AllPassed -> _messages.tryEmit("Tout le monde passe : on redistribue.")
            is GameEvent.AnnouncementsDeclared -> {
                val list = event.announcements
                bubble(event.seat, list.joinToString(" + ") { it.displayLabel } + " · ${list.sumOf { it.points }}", 4_000)
                showCards(event.seat, list.flatMap { it.cards }.distinct())
                sound(GameSound.BELOTE)
            }
            is GameEvent.AnnouncementsForfeited -> if (event.seat == Seat.SOUTH) {
                _messages.tryEmit("Annonce non déclarée avant de jouer : elle est perdue.")
            }
            is GameEvent.AnnouncementsCompared -> _messages.tryEmit(
                when (event.winner) {
                    null -> "Annonces à égalité : personne ne marque."
                    com.coinche.domain.model.Team.NORTH_SOUTH -> "Meilleure annonce : Nous marquons ${event.points.northSouth} points."
                    else -> "Meilleure annonce : Eux marquent ${event.points.eastWest} points."
                },
            )
            is GameEvent.CardPlayed -> sound(GameSound.CARD)
            is GameEvent.BeloteSaid -> bubble(event.seat, if (event.isRebelote) "Rebelote !" else "Belote !").also { sound(GameSound.BELOTE) }
            is GameEvent.TrickWon -> sound(GameSound.TRICK)
            is GameEvent.RoundEnded -> {
                val r = event.result
                val weWon = (r.contract.takerTeam == com.coinche.domain.model.Team.NORTH_SOUTH) == r.contractMade
                sound(if (weWon) GameSound.SUCCESS else GameSound.FAILURE)
            }
            else -> Unit
        }
    }

    // ==================================================================================== Messages vocaux

    /** Bouton micro enfoncé : l'enregistrement s'arrête et part tout seul au bout de 3 s. */
    fun startVoice() {
        if (code == null || _recording.value) return
        // Musique coupée pendant l'enregistrement : le micro ne doit capter que la voix.
        music.hold()
        if (!voiceRecorder.start()) {
            music.unhold()
            _messages.tryEmit("Micro indisponible")
            return
        }
        _recording.value = true
        haptic(Haptic.TICK)
        recordTimeout = viewModelScope.launch {
            delay(VoiceMessage.MAX_DURATION_MS)
            stopVoice()
        }
    }

    /** Bouton micro relâché (ou 3 s écoulées) : envoi à la table. */
    fun stopVoice() {
        if (!_recording.value) return
        recordTimeout?.cancel()
        recordTimeout = null
        _recording.value = false
        val audio = voiceRecorder.stop()
        music.unhold()
        val target = code
        if (audio == null || target == null) {
            _messages.tryEmit("Maintenez le micro pour parler (3 secondes maximum)")
            return
        }
        bubble(Seat.SOUTH, "🎤", 1_200)
        viewModelScope.launch { repository.sendVoice(target, audio).onFailure(::report) }
    }

    private fun onVoice(message: VoiceMessage) {
        val seat = currentRoom?.seatOf(message.from)?.let(rotation::toView)
        // Musique coupée le temps du message, puis reprise automatique.
        music.hold()
        voicePlayer.play(message.audio, onDone = music::unhold)
        if (seat != null) bubble(seat, "🎤 ${message.name}", VoiceMessage.MAX_DURATION_MS)
        else _messages.tryEmit("🎤 ${message.name}")
    }

    private fun stopVoiceChannel() {
        voiceJob?.cancel()
        voiceJob = null
        recordTimeout?.cancel()
        if (_recording.value) music.unhold()
        _recording.value = false
        voiceRecorder.cancel()
        voicePlayer.release()
    }

    // ==================================================================================== Retours

    private fun report(error: Throwable) {
        _messages.tryEmit(
            when (error) {
                is MultiplayerError.NotSignedIn -> "Mode en ligne indisponible : vérifiez la connexion Internet (ou la configuration Firebase)."
                is MultiplayerError -> error.message ?: "Erreur"
                else -> "Erreur réseau : ${error.message}"
            },
        )
    }

    private fun sound(sound: GameSound) {
        if (settings.value.soundEnabled) soundPlayer.play(sound)
    }

    private fun haptic(haptic: Haptic) {
        if (settings.value.hapticsEnabled) _haptics.tryEmit(haptic)
    }

    private fun bubble(seat: Seat, text: String, durationMs: Long = 1_600) {
        _bubbles.update { it + (seat to text) }
        viewModelScope.launch {
            delay(durationMs)
            _bubbles.update { current -> if (current[seat] == text) current - seat else current }
        }
    }

    private fun showCards(seat: Seat, cards: List<Card>) {
        _shownCards.update { it + (seat to cards) }
        viewModelScope.launch {
            delay(4_000)
            _shownCards.update { current -> if (current[seat] == cards) current - seat else current }
        }
    }

    override fun onCleared() {
        observeJob?.cancel()
        stopVoiceChannel()
    }
}
