package com.coinche.app.di

import com.coinche.app.feedback.AndroidSoundPlayer
import com.coinche.app.feedback.AndroidVoicePlayer
import com.coinche.app.feedback.AndroidVoiceRecorder
import com.coinche.app.feedback.MusicPlayer
import com.coinche.app.feedback.VoicePlayer
import com.coinche.app.feedback.VoiceRecorder
import com.coinche.app.feedback.SoundPlayer
import com.coinche.app.presentation.game.GameViewModel
import com.coinche.app.presentation.online.OnlineViewModel
import com.coinche.app.presentation.settings.SettingsViewModel
import com.coinche.domain.multiplayer.MultiplayerRepository
import com.coinche.domain.multiplayer.SocialRepository
import com.coinche.network.FirebaseMultiplayerRepository
import com.coinche.network.FirebaseSocialRepository
import com.coinche.app.presentation.menu.HomeViewModel
import com.coinche.app.presentation.stats.StatsViewModel
import com.coinche.data.DataStoreSettingsRepository
import com.coinche.data.DataStoreStatsRepository
import com.coinche.data.FileGameSaveRepository
import com.coinche.domain.ai.CoincheBot
import com.coinche.domain.engine.Dealer
import com.coinche.domain.engine.GameEngine
import com.coinche.domain.repository.GameSaveRepository
import com.coinche.domain.repository.SettingsRepository
import com.coinche.domain.repository.StatsRepository
import kotlinx.coroutines.CoroutineScope
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Le moteur vit dans le scope du ViewModel : on injecte une fabrique plutôt qu'une instance. */
fun interface GameEngineFactory {
    fun create(scope: CoroutineScope): GameEngine
}

val dataModule = module {
    // Un seul DataStore / fichier par processus → singletons.
    single<SettingsRepository> { DataStoreSettingsRepository.create(androidContext()) }
    single<StatsRepository> { DataStoreStatsRepository.create(androidContext()) }
    single<GameSaveRepository> { FileGameSaveRepository.create(androidContext()) }
}

val appModule = module {
    single<SoundPlayer> { AndroidSoundPlayer() }
    single { MusicPlayer(androidContext()) }
    // Bots et vitesse réels sont fournis à chaque nouvelle partie, d'après les réglages.
    single<GameEngineFactory> { GameEngineFactory { scope -> GameEngine(scope, CoincheBot.table(), Dealer()) } }
    viewModel { GameViewModel(get(), get(), get(), get(), get()) }
    viewModel { SettingsViewModel(get()) }
    viewModel { StatsViewModel(get(), get()) }
    viewModel { HomeViewModel(get(), get(), get()) }
}

val onlineModule = module {
    // Firebase est initialisé paresseusement : sans google-services.json, l'appli démarre quand même
    // et le mode en ligne affiche simplement « indisponible ».
    single<MultiplayerRepository> { FirebaseMultiplayerRepository() }
    single<SocialRepository> { FirebaseSocialRepository(get()) }
    factory<VoiceRecorder> { AndroidVoiceRecorder(androidContext()) }
    factory<VoicePlayer> { AndroidVoicePlayer(androidContext()) }
    viewModel { OnlineViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
}
