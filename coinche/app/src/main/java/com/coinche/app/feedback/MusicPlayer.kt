package com.coinche.app.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.coinche.app.R

/**
 * Musique d'ambiance jouée en boucle (res/raw/musique_attente.ogg), à volume modéré pour laisser
 * entendre les effets sonores. Singleton d'application :
 * - [setWanted] : appli visible ET réglage « Musique » activé (piloté par MainActivity) ;
 * - [hold] / [unhold] : coupure temporaire, par exemple pendant qu'on enregistre ou écoute un message vocal.
 * La musique ne joue que si elle est voulue et qu'aucune coupure n'est en cours.
 * Toute erreur audio est ignorée : le jeu continue sans musique.
 */
class MusicPlayer(private val context: Context) {

    private var player: MediaPlayer? = null
    private var wanted = false
    private var holds = 0

    @Synchronized
    fun setWanted(value: Boolean) {
        wanted = value
        apply()
    }

    @Synchronized
    fun hold() {
        holds++
        apply()
    }

    @Synchronized
    fun unhold() {
        holds = (holds - 1).coerceAtLeast(0)
        apply()
    }

    @Synchronized
    fun release() {
        runCatching { player?.release() }
        player = null
    }

    private fun apply() {
        if (wanted && holds == 0) play() else pause()
    }

    private fun play() {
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

    private fun pause() {
        runCatching { player?.takeIf { it.isPlaying }?.pause() }
    }

    private companion object {
        const val TAG = "CoincheMusic"
        const val VOLUME = 0.35f
    }
}
