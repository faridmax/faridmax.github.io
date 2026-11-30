package com.coinche.app.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.coinche.app.R

/**
 * Musique d'ambiance jouée en boucle (res/raw/musique_attente.ogg), à volume modéré pour laisser
 * entendre les effets sonores. Le lecteur est créé à la première lecture et libéré par [release].
 * Toute erreur audio est ignorée : le jeu continue sans musique.
 */
class MusicPlayer(private val context: Context) {

    private var player: MediaPlayer? = null

    fun play() {
        runCatching {
            val p = player ?: MediaPlayer.create(context.applicationContext, R.raw.musique_attente)?.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                isLooping = true
                setVolume(VOLUME, VOLUME)
            }.also { player = it } ?: return
            if (!p.isPlaying) p.start()
        }.onFailure { Log.w(TAG, "Lecture de la musique impossible", it) }
    }

    fun pause() {
        runCatching { player?.takeIf { it.isPlaying }?.pause() }
    }

    fun release() {
        runCatching { player?.release() }
        player = null
    }

    private companion object {
        const val TAG = "CoincheMusic"
        const val VOLUME = 0.35f
    }
}
