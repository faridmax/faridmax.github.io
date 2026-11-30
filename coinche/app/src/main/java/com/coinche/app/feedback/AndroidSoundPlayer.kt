package com.coinche.app.feedback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log

/**
 * Joue les sons synthétisés via des AudioTrack en mode STATIC (un par son, créé à la demande).
 * Durée de vie : application (singleton Koin). Toute erreur audio est ignorée : le jeu continue sans son.
 */
class AndroidSoundPlayer : SoundPlayer {

    private val tracks = mutableMapOf<GameSound, AudioTrack>()

    @Synchronized
    override fun play(sound: GameSound) {
        runCatching {
            val track = tracks.getOrPut(sound) { createTrack(SoundSynth.render(sound)) }
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        }.onFailure { Log.w(TAG, "Lecture du son $sound impossible", it) }
    }

    @Synchronized
    fun release() {
        tracks.values.forEach { it.release() }
        tracks.clear()
    }

    private fun createTrack(pcm: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SoundSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        return track
    }

    private companion object {
        const val TAG = "CoincheSound"
    }
}
