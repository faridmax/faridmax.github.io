package com.coinche.app.feedback

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synthèse PCM 16 bits mono des effets sonores. Code pur (testable sur JVM), aucune ressource audio.
 * - CARD    : petit claquement de carte (bruit filtré, décroissance rapide)
 * - TRICK   : glissement du pli ramassé (bruit doux en cloche)
 * - BELOTE  : carillon deux notes
 * - COINCHE : coup sourd
 * - SUCCESS : arpège montant do-mi-sol
 * - FAILURE : deux notes descendantes
 */
object SoundSynth {

    const val SAMPLE_RATE = 44_100

    fun render(sound: GameSound): ShortArray = toPcm(
        when (sound) {
            GameSound.CARD -> noise(40, amplitude = 0.45, smoothing = 0.35) { t, d -> exp(-t / 0.008) * (1 - t / d) }
            GameSound.TRICK -> noise(170, amplitude = 0.22, smoothing = 0.12) { t, d -> sin(PI * t / d) }
            GameSound.BELOTE -> tone(880.0, 90, 0.28) + tone(1175.0, 160, 0.28)
            GameSound.COINCHE -> mix(tone(160.0, 110, 0.5), noise(60, 0.25, 0.2) { t, _ -> exp(-t / 0.01) })
            GameSound.SUCCESS -> tone(523.25, 110, 0.25) + tone(659.25, 110, 0.25) + tone(783.99, 240, 0.25)
            GameSound.FAILURE -> tone(392.0, 170, 0.25) + tone(293.66, 280, 0.25)
        },
    )

    private fun samples(durationMs: Int) = SAMPLE_RATE * durationMs / 1000

    /** Sinus (+ harmonique) avec attaque courte et décroissance exponentielle : son de cloche. */
    private fun tone(freq: Double, durationMs: Int, amplitude: Double): DoubleArray {
        val duration = durationMs / 1000.0
        return DoubleArray(samples(durationMs)) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val attack = (t / 0.004).coerceAtMost(1.0)
            val envelope = attack * exp(-3.0 * t / duration)
            amplitude * envelope * (sin(2 * PI * freq * t) + 0.25 * sin(4 * PI * freq * t))
        }
    }

    /** Bruit blanc passé dans un passe-bas à un pôle, modulé par [envelope](t, durée). */
    private fun noise(
        durationMs: Int,
        amplitude: Double,
        smoothing: Double,
        envelope: (Double, Double) -> Double,
    ): DoubleArray {
        val duration = durationMs / 1000.0
        val random = Random(durationMs) // déterministe : même son à chaque fois
        var filtered = 0.0
        return DoubleArray(samples(durationMs)) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            filtered += smoothing * (random.nextDouble(-1.0, 1.0) - filtered)
            amplitude * envelope(t, duration) * filtered * 3
        }
    }

    private fun mix(a: DoubleArray, b: DoubleArray): DoubleArray =
        DoubleArray(maxOf(a.size, b.size)) { i -> a.getOrElse(i) { 0.0 } + b.getOrElse(i) { 0.0 } }

    private fun toPcm(signal: DoubleArray): ShortArray =
        ShortArray(signal.size) { i -> (signal[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }
}
