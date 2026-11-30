package com.coinche.domain.ai

import com.coinche.domain.engine.PlayerView
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.Seat
import kotlin.random.Random

/** Niveaux de difficulté : probabilité qu'un bot joue un coup légal au hasard au lieu du coup réfléchi. */
enum class BotLevel(val label: String, val mistakeRate: Double) {
    BEGINNER("Débutant", 0.25),
    NORMAL("Confirmé", 0.05),
    EXPERT("Expert", 0.0),
}

/** Bot complet : enchères ([BiddingBot]) + jeu de la carte ([PlayingBot]). */
class CoincheBot(
    private val level: BotLevel = BotLevel.NORMAL,
    private val random: Random = Random.Default,
) : BotStrategy {

    private val fallback = RandomBot(random)

    override fun chooseBid(view: PlayerView): BidAction =
        if (mistake()) BidAction.Pass else BiddingBot.choose(view)

    override fun chooseCard(view: PlayerView): Card =
        if (mistake()) fallback.chooseCard(view) else PlayingBot.choose(view)

    private fun mistake(): Boolean = level.mistakeRate > 0.0 && random.nextDouble() < level.mistakeRate

    companion object {
        /** Les trois bots de la table : partenaire Nord, adversaires Est et Ouest. */
        fun table(level: BotLevel = BotLevel.NORMAL, random: Random = Random.Default): Map<Seat, BotStrategy> =
            listOf(Seat.EAST, Seat.NORTH, Seat.WEST).associateWith { CoincheBot(level, random) }
    }
}
