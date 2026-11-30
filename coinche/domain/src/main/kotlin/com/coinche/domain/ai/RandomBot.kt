package com.coinche.domain.ai

import com.coinche.domain.engine.PlayerView
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.TrumpMode
import kotlin.random.Random

/**
 * Bot provisoire (joue au hasard parmi les coups légaux). Sert aux tests de simulation
 * et à faire tourner le moteur avant l'IA de l'étape 3.
 */
class RandomBot(private val random: Random = Random.Default) : BotStrategy {

    override fun chooseBid(view: PlayerView): BidAction {
        val options = checkNotNull(view.bidOptions) { "Ce n'est pas au tour de ${view.seat.label} de parler" }
        val roll = random.nextDouble()
        return when {
            options.canSurcoinche && roll < 0.10 -> BidAction.Surcoinche
            options.canCoinche && roll < 0.05 -> BidAction.Coinche
            options.canTake && roll < 0.30 -> BidAction.Take(
                level = options.availableLevels.take(3).random(random),
                trumpMode = TrumpMode.ALL.random(random),
            )
            else -> BidAction.Pass
        }
    }

    override fun chooseCard(view: PlayerView): Card =
        view.legalCards.ifEmpty { error("Aucune carte jouable pour ${view.seat.label}") }.random(random)
}
