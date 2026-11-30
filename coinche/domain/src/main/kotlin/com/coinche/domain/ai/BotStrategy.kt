package com.coinche.domain.ai

import com.coinche.domain.engine.PlayerView
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card

/**
 * Contrat d'un joueur artificiel. Il ne voit que sa [PlayerView].
 * Doit toujours renvoyer une action légale (bidOptions / legalCards).
 */
interface BotStrategy {
    fun chooseBid(view: PlayerView): BidAction
    fun chooseCard(view: PlayerView): Card
}
