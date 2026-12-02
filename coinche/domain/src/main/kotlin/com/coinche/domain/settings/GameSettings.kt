package com.coinche.domain.settings

import com.coinche.domain.ai.BotLevel
import com.coinche.domain.engine.EngineTiming
import com.coinche.domain.rules.GameRules

/** Vitesse des bots et des animations. */
enum class GameSpeed(val label: String, val factor: Double) {
    SLOW("Lente", 1.5),
    NORMAL("Normale", 1.0),
    FAST("Rapide", 0.6);

    val timing: EngineTiming
        get() {
            val base = EngineTiming()
            return EngineTiming(
                botBidDelayMs = (base.botBidDelayMs * factor).toLong(),
                botPlayDelayMs = (base.botPlayDelayMs * factor).toLong(),
                trickDisplayMs = (base.trickDisplayMs * factor).toLong(),
                redealDelayMs = (base.redealDelayMs * factor).toLong(),
                dealAnimationMs = (base.dealAnimationMs * factor).toLong(),
            )
        }
}

/** Préférences du joueur, persistées par la couche data. */
data class GameSettings(
    val playerName: String = DEFAULT_NAME,
    val botLevel: BotLevel = BotLevel.NORMAL,
    val speed: GameSpeed = GameSpeed.NORMAL,
    val rules: GameRules = GameRules(),
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    /** Numéro du portrait choisi (dessiné par l'appli). */
    val avatar: Int = 0,
) {
    companion object {
        const val DEFAULT_NAME = "Vous"
        const val MAX_NAME_LENGTH = 12
        val TARGET_SCORES = listOf(1000, 2000, 3000)
    }
}
