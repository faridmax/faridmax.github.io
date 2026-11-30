package com.coinche.app.feedback

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synthèse PCM 16 bits mono des effets sonores. Code pur (testable sur JVM), aucune ressource audio.
 * Sons volontairement doux : volume modéré, attaques arrondies, sinus purs (timbre de marimba / bois),
 * fondu de sortie pour éviter tout « clic ».
 * - CARD    : frôlement feutré d'une carte posée (bruit très filtré)
 * - TRICK   : léger glissement du pli ramassé
 * - BELOTE  : deux notes de marimba
 * - COINCHE : toc boisé grave
 * - SUCCESS : arpège montant do-mi-sol, notes qui se chevauchent
 * - FAILURE : deux notes descendantes feutrées
 */
object SoundSynth {

    const val SAMPLE_RATE = 44_100

    fun render(sound: GameSound): ShortArray = toPcm(
        fadeOut(
            when (sound) {
                GameSound.CARD -> noise(70, amplitude = 0.16, smoothing = 0.10) { t, d -> soft(t, 0.003) * exp(-t / 0.018) * (1 - t / d) }
                GameSound.TRICK -> noise(220, amplitude = 0.08, smoothing = 0.05) { t, d -> sin(PI * t / d) }
                GameSound.BELOTE -> seq(tone(659.25, 260, 0.16), tone(880.0, 380, 0.16), offsetMs = 120)
                GameSound.COINCHE -> tone(196.0, 220, 0.30, attackMs = 3.0, decay = 5.0)
                GameSound.SUCCESS -> seq(
                    seq(tone(523.25, 320, 0.13), tone(659.25, 320, 0.13), offsetMs = 110),
                    tone(783.99, 520, 0.14), offsetMs = 220,
                )
                GameSound.FAILURE -> seq(tone(392.0, 340, 0.13), tone(311.13, 520, 0.13), offsetMs = 200)
            },
        ),
    )

    private fun samples(durationMs: Int) = SAMPLE_RATE * durationMs / 1000

    /** Sinus pur (+ légère octave) avec attaque arrondie et décroissance exponentielle : son de marimba. */
    private fun tone(freq: Double, durationMs: Int, amplitude: Double, attackMs: Double = 12.0, decay: Double = 3.5): DoubleArray {
        val duration = durationMs / 1000.0
        return DoubleArray(samples(durationMs)) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val envelope = soft(t, attackMs / 1000) * exp(-decay * t / duration)
            amplitude * envelope * (sin(2 * PI * freq * t) + 0.08 * sin(4 * PI * freq * t))
        }
    }

    /** Montée en demi-sinus sur [attack] secondes (pas de front raide). */
    private fun soft(t: Double, attack: Double): Double =
        if (t >= attack) 1.0 else sin(PI / 2 * t / attack)

    /** [b] démarre [offsetMs] après le début de [a] ; les deux se superposent. */
    private fun seq(a: DoubleArray, b: DoubleArray, offsetMs: Int): DoubleArray {
        val offset = samples(offsetMs)
        return DoubleArray(maxOf(a.size, offset + b.size)) { i ->
            a.getOrElse(i) { 0.0 } + b.getOrElse(i - offset) { 0.0 }
        }
    }

    /** Fondu linéaire sur les 15 dernières ms. */
    private fun fadeOut(signal: DoubleArray): DoubleArray {
        val n = minOf(samples(15), signal.size)
        for (k in 0 until n) signal[signal.size - 1 - k] *= k.toDouble() / n
        return signal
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

    private fun toPcm(signal: DoubleArray): ShortArray =
        ShortArray(signal.size) { i -> (signal[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }
}
