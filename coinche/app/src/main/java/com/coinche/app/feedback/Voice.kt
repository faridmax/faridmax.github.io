package com.coinche.app.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.coinche.domain.multiplayer.VoiceMessage
import java.io.File

/** Enregistre un message vocal court (micro → AAC mono 16 kHz, 24 kbit/s : ~9 Ko pour 3 s). */
interface VoiceRecorder {
    /** Démarre l'enregistrement ; false si le micro est indisponible. */
    fun start(): Boolean

    /** Arrête et renvoie le fichier compressé (null si trop court ou en erreur). */
    fun stop(): ByteArray?

    fun cancel()
}

/** Joue les messages vocaux reçus, un à la fois (un nouveau message coupe le précédent). */
interface VoicePlayer {
    /** Joue [audio] ; [onDone] est appelé une fois, à la fin, en cas d'erreur ou si un autre message le coupe. */
    fun play(audio: ByteArray, onDone: () -> Unit)
    fun release()
}

class AndroidVoiceRecorder(private val context: Context) : VoiceRecorder {

    private var recorder: MediaRecorder? = null
    private var startedAt = 0L
    private val file get() = File(context.cacheDir, "voice_out.m4a")

    @Synchronized
    override fun start(): Boolean {
        cancel()
        return runCatching {
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(16_000)
            r.setAudioEncodingBitRate(24_000)
            // Filet de sécurité : le ViewModel arrête déjà l'enregistrement à 3 s.
            r.setMaxDuration((VoiceMessage.MAX_DURATION_MS + 200).toInt())
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            startedAt = System.currentTimeMillis()
            true
        }.getOrElse {
            Log.w(TAG, "Micro indisponible", it)
            cancel()
            false
        }
    }

    @Synchronized
    override fun stop(): ByteArray? {
        val r = recorder ?: return null
        recorder = null
        val duration = System.currentTimeMillis() - startedAt
        val ok = runCatching { r.stop() }.isSuccess // échoue si rien n'a été enregistré
        r.release()
        if (!ok || duration < MIN_DURATION_MS) return null
        return runCatching { file.readBytes() }.getOrNull()
            ?.takeIf { it.isNotEmpty() && it.size <= VoiceMessage.MAX_AUDIO_BYTES }
    }

    @Synchronized
    override fun cancel() {
        recorder?.let { r ->
            runCatching { r.stop() }
            r.release()
        }
        recorder = null
    }

    private companion object {
        const val TAG = "CoincheVoice"
        const val MIN_DURATION_MS = 300L
    }
}

class AndroidVoicePlayer(private val context: Context) : VoicePlayer {

    private var player: MediaPlayer? = null
    private var counter = 0
    private var done: (() -> Unit)? = null

    @Synchronized
    override fun play(audio: ByteArray, onDone: () -> Unit) {
        release()
        done = onDone
        runCatching {
            // Fichier distinct à chaque message : l'ancien peut encore être lu par le lecteur qu'on libère.
            val file = File(context.cacheDir, "voice_in_${counter++ % 2}.m4a").apply { writeBytes(audio) }
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener { mp -> finished(mp) }
                setOnErrorListener { mp, _, _ -> finished(mp); true }
                setVolume(1f, 1f)
                prepare()
                start()
            }
        }.onFailure {
            Log.w("CoincheVoice", "Lecture du message vocal impossible", it)
            release()
        }
    }

    @Synchronized
    private fun finished(mp: MediaPlayer) {
        if (player === mp) release() else runCatching { mp.release() }
    }

    @Synchronized
    override fun release() {
        player?.let { runCatching { it.release() } }
        player = null
        done?.also { done = null }?.invoke()
    }
}
