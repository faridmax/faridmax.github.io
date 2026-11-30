package com.coinche.domain.rules

import com.coinche.domain.model.BidAction
import com.coinche.domain.model.BiddingState
import com.coinche.domain.model.CoincheLevel
import com.coinche.domain.model.Contract
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.Seat

/** Ce qu'un joueur a le droit d'annoncer à son tour. Sert à l'UI (boutons actifs) et aux bots. */
data class BidOptions(
    val availableLevels: List<ContractLevel>,
    val canCoinche: Boolean,
    val canSurcoinche: Boolean,
) {
    val canPass: Boolean get() = true
    val canTake: Boolean get() = availableLevels.isNotEmpty()
}

/**
 * Règles des enchères :
 * - prise : palier strictement supérieur à la dernière prise (on peut surenchérir sur son partenaire) ;
 * - coinche : par un adversaire de la dernière prise, si elle n'est pas déjà coinchée ;
 * - surcoinche : par l'équipe preneuse, sur une prise coinchée ; elle clôt immédiatement les enchères ;
 * - fin : 3 passes consécutives après une prise (ou une coinche) ; 4 passes sans prise → redistribution.
 */
object BiddingRules {

    sealed interface Outcome {
        data object Ongoing : Outcome
        data object AllPassed : Outcome
        data class Done(val contract: Contract) : Outcome
    }

    fun outcome(bidding: BiddingState): Outcome {
        if (bidding.allPassed) return Outcome.AllPassed
        val contract = bidding.currentContract ?: return Outcome.Ongoing
        return when {
            contract.coincheLevel == CoincheLevel.SURCOINCHED -> Outcome.Done(contract)
            bidding.consecutivePasses >= 3 -> Outcome.Done(contract)
            else -> Outcome.Ongoing
        }
    }

    fun options(bidding: BiddingState, seat: Seat, rules: GameRules = GameRules()): BidOptions {
        val take = bidding.highestTake
        val level = bidding.coincheLevel
        val takeLevel = (take?.action as? BidAction.Take)?.level

        val availableLevels = when {
            level == CoincheLevel.SURCOINCHED -> emptyList()
            level == CoincheLevel.COINCHED && !rules.allowOverbidAfterCoinche -> emptyList()
            takeLevel == null -> ContractLevel.entries.toList()
            else -> takeLevel.higherLevels()
        }
        return BidOptions(
            availableLevels = availableLevels,
            canCoinche = take != null && level == CoincheLevel.NONE && take.seat.isOpponentOf(seat),
            canSurcoinche = take != null && level == CoincheLevel.COINCHED && take.seat.team == seat.team,
        )
    }

    fun isLegal(action: BidAction, seat: Seat, bidding: BiddingState, rules: GameRules = GameRules()): Boolean {
        val options = options(bidding, seat, rules)
        return when (action) {
            BidAction.Pass -> options.canPass
            is BidAction.Take -> action.level in options.availableLevels
            BidAction.Coinche -> options.canCoinche
            BidAction.Surcoinche -> options.canSurcoinche
        }
    }
}
