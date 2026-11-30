package com.coinche.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.coinche.app.feedback.MusicPlayer
import com.coinche.app.presentation.navigation.CoincheNavHost
import com.coinche.app.ui.theme.CoincheTheme
import com.coinche.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val settingsRepository: SettingsRepository by inject()
    private val music: MusicPlayer by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Plein écran immersif : la table occupe tout l'écran (balayer le bord pour revoir les barres).
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // Musique en boucle tant que l'appli est visible et que le réglage « Musique » est activé.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    settingsRepository.settings.map { it.musicEnabled }.distinctUntilChanged().collect { enabled ->
                        music.setWanted(enabled)
                    }
                } finally {
                    music.setWanted(false)
                }
            }
        }
        setContent {
            CoincheTheme {
                CoincheNavHost()
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) music.release()
        super.onDestroy()
    }
}
