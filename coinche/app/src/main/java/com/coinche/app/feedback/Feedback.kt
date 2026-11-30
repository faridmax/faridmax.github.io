package com.coinche.app.feedback

/** Sons du jeu, tous synthétisés (aucun fichier audio à embarquer). */
enum class GameSound { CARD, TRICK, BELOTE, COINCHE, SUCCESS, FAILURE }

/** Retours haptiques, traduits en HapticFeedbackConstants par l'UI. */
enum class Haptic { TICK, CONFIRM, HEAVY }

interface SoundPlayer {
    fun play(sound: GameSound)
}
