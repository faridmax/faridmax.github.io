package com.coinche.domain.engine

import com.coinche.domain.model.Announcement
import com.coinche.domain.model.Bid
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.PlayerType
import com.coinche.domain.model.TeamScores
import com.coinche.domain.model.BiddingState
import com.coinche.domain.model.Card
import com.coinche.domain.model.CompletedTrick
import com.coinche.domain.model.Contract
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Trick
import com.coinche.domain.rules.AnnouncementDetector
import com.coinche.domain.rules.BiddingRules
import com.coinche.domain.rules.CardValues
import com.coinche.domain.rules.PlayRules
import com.coinche.domain.rules.ScoreCalculator

/**
 * La machine à états : fonction PURE (état, action) → nouvel état + événements.
 * Aucune coroutine, aucun hasard, aucune horloge : 100 % testable.
 * Toute action illégale renvoie [ReduceResult.Invalid] sans modifier l'état.
 */
object GameReducer {

    fun reduce(state: GameState, action: GameAction): ReduceResult = when (action) {
        is GameAction.StartRound -> startRound(state, action.deck)
        is GameAction.PlaceBid -> placeBid(state, action.seat, action.action)
        is GameAction.PlayCard -> playCard(state, action.seat, action.card)
        is GameAction.DeclareAnnouncements -> declare(state, action.seat)
        GameAction.CollectTrick -> collectTrick(state)
    }

    // ---------------------------------------------------------------------------------- Distribution

    private fun startRound(state: GameState, deck: List<Card>): ReduceResult {
        val phase = state.phase
        val canDeal = phase == GamePhase.NotStarted || phase == GamePhase.Redeal || phase is GamePhase.RoundOver
        if (!canDeal) return invalid("Impossible de distribuer pendant la phase $phase")
        if (deck.size != Card.DECK_SIZE || deck.toSet() != Card.FULL_DECK.toSet()) return invalid("Paquet invalide")

        // Le donneur tourne à chaque donne, y compris après une redistribution.
        val dealer = if (phase == GamePhase.NotStarted) state.dealer else state.dealer.next()
        val hands = Dealer.deal(deck, dealer)
        val opener = dealer.next()

        val next = state.copy(
            phase = GamePhase.Bidding,
            players = state.players.mapValues { (seat, player) -> player.withHand(hands.getValue(seat)) },
            dealer = dealer,
            currentSeat = opener,
            bidding = BiddingState(opener),
            contract = null,
            currentTrick = null,
            completedTricks = emptyList(),
            announcements = emptyList(),
            roundNumber = state.roundNumber + 1,
        )
        return ok(next, listOf(GameEvent.RoundStarted(next.roundNumber, dealer)))
    }

    // ---------------------------------------------------------------------------------- Enchères

    private fun placeBid(state: GameState, seat: Seat, action: BidAction): ReduceResult {
        if (state.phase != GamePhase.Bidding) return invalid("Pas en phase d'enchères")
        val bidding = state.bidding ?: return invalid("Enchères non initialisées")
        if (seat != bidding.nextSeat) return invalid("Ce n'est pas à ${seat.label} de parler")
        if (!BiddingRules.isLegal(action, seat, bidding, state.rules)) {
            return invalid("Enchère non autorisée : ${action.label}")
        }

        val bid = Bid(seat, action)
        val updated = bidding.with(bid)
        val events = mutableListOf<GameEvent>(GameEvent.BidPlaced(bid))
        val next = state.copy(bidding = updated)

        return when (val outcome = BiddingRules.outcome(updated)) {
            BiddingRules.Outcome.Ongoing -> ok(next.copy(currentSeat = updated.nextSeat), events)
            BiddingRules.Outcome.AllPassed -> {
                events += GameEvent.AllPassed
                ok(next.copy(phase = GamePhase.Redeal), events)
            }
            is BiddingRules.Outcome.Done -> startPlay(next, outcome.contract, events)
        }
    }

    private fun startPlay(state: GameState, contract: Contract, events: MutableList<GameEvent>): ReduceResult {
        val announcements = Seat.entries.flatMap { seat ->
            AnnouncementDetector.detect(seat, state.hand(seat), contract.trumpMode, state.rules)
        }
        val leader = state.dealer.next() // l'entame revient au joueur qui suit le donneur

        // Les annonces sont détectées ici mais restent cachées : chacun les déclare au premier pli.
        events += GameEvent.ContractSet(contract)

        return ok(
            state.copy(
                phase = GamePhase.Playing,
                contract = contract,
                currentTrick = Trick(leader),
                currentSeat = leader,
                announcements = announcements,
            ),
            events,
        )
    }

    // ---------------------------------------------------------------------------------- Jeu de la carte

    private fun playCard(state: GameState, seat: Seat, card: Card): ReduceResult {
        if (state.phase != GamePhase.Playing) return invalid("Pas en phase de jeu")
        val contract = state.contract ?: return invalid("Aucun contrat")
        val trick = state.currentTrick ?: return invalid("Aucun pli en cours")
        if (seat != trick.nextSeat) return invalid("Ce n'est pas à ${seat.label} de jouer")
        val hand = state.hand(seat)
        if (card !in hand) return invalid("$card n'est pas dans la main de ${seat.label}")
        if (!PlayRules.isLegal(card, hand, trick, contract.trumpMode, state.rules)) {
            return invalid("Carte non autorisée : $card")
        }

        val events = mutableListOf<GameEvent>()
        var base = state

        // Premier pli : on annonce en posant sa première carte. Les bots (et le joueur, si l'option
        // « annonces automatiques » est active) déclarent d'office ; sinon l'annonce non déclarée est perdue.
        val pending = state.pendingAnnouncements(seat)
        if (pending.isNotEmpty()) {
            if (state.player(seat).type == PlayerType.BOT || state.rules.autoDeclareAnnouncements) {
                base = base.withDeclared(seat)
                events += GameEvent.AnnouncementsDeclared(seat, base.declaredAnnouncements(seat))
            } else {
                events += GameEvent.AnnouncementsForfeited(seat, pending)
                base = base.copy(announcements = base.announcements - pending.toSet())
            }
        }

        val newTrick = trick.play(seat, card)
        events += GameEvent.CardPlayed(seat, card)
        var next = base.updatePlayer(seat) { it.removeCard(card) }.copy(currentTrick = newTrick)

        // Belote quand on pose la première des deux cartes, Rebelote pour la seconde.
        state.announcements
            .firstOrNull { it.type.isBelote && it.seat == seat && card in it.cards }
            ?.let { belote ->
                val other = belote.cards.first { it != card }
                events += GameEvent.BeloteSaid(seat, isRebelote = other !in next.hand(seat))
            }

        next = if (newTrick.isComplete) {
            val winner = checkNotNull(newTrick.currentWinner(contract.trumpMode)).seat
            next.copy(phase = GamePhase.TrickCompleted(winner), currentSeat = winner)
        } else {
            next.copy(currentSeat = checkNotNull(newTrick.nextSeat))
        }
        return ok(next, events)
    }

    private fun collectTrick(state: GameState): ReduceResult {
        val phase = (state.phase as? GamePhase.TrickCompleted) ?: return invalid("Aucun pli à ramasser")
        val contract = state.contract ?: return invalid("Aucun contrat")
        val trick = state.currentTrick ?: return invalid("Aucun pli en cours")

        val isLast = state.completedTricks.size == GameState.TRICKS_PER_ROUND - 1
        val points = trick.points(contract.trumpMode) + if (isLast) CardValues.DIX_DE_DER else 0
        val completed = state.completedTricks + CompletedTrick(trick, phase.winner, points, isLast)
        val events = mutableListOf<GameEvent>(GameEvent.TrickWon(phase.winner, points, isLast))

        // Fin du premier pli : comparaison des annonces déclarées.
        if (state.completedTricks.isEmpty()) {
            val declared = state.announcements.filter { it.declared && !it.type.isBelote }
            if (declared.isNotEmpty()) {
                val best = AnnouncementDetector.winningTeam(declared, contract.trumpMode, state.dealer.next())
                val pts = if (best == null) TeamScores.ZERO
                else TeamScores.ZERO.add(best, declared.filter { it.team == best }.sumOf { it.points })
                events += GameEvent.AnnouncementsCompared(best, pts)
            }
        }

        if (!isLast) {
            return ok(
                state.copy(
                    phase = GamePhase.Playing,
                    completedTricks = completed,
                    currentTrick = Trick(phase.winner), // le gagnant entame le pli suivant
                    currentSeat = phase.winner,
                ),
                events,
            )
        }

        val result = ScoreCalculator.compute(
            contract = contract,
            tricks = completed,
            announcements = state.announcements,
            rules = state.rules,
            firstSeat = state.dealer.next(),
        )
        val scores = state.scores + result.awardedPoints
        val winner = ScoreCalculator.gameWinner(scores, state.rules.targetScore)

        events += GameEvent.RoundEnded(result)
        val newPhase = if (winner != null) {
            events += GameEvent.GameEnded(winner, scores)
            GamePhase.GameOver(winner, result)
        } else {
            GamePhase.RoundOver(result)
        }

        return ok(
            state.copy(
                phase = newPhase,
                completedTricks = completed,
                currentTrick = null,
                scores = scores,
                history = state.history + result,
            ),
            events,
        )
    }

    // ---------------------------------------------------------------------------------- Annonces

    private fun declare(state: GameState, seat: Seat): ReduceResult {
        if (state.phase != GamePhase.Playing || state.completedTricks.isNotEmpty()) {
            return invalid("Les annonces se font au premier pli")
        }
        if (state.currentTrick?.plays.orEmpty().any { it.seat == seat }) {
            return invalid("Trop tard : il fallait annoncer avant de jouer votre carte")
        }
        if (state.pendingAnnouncements(seat).isEmpty()) return invalid("Aucune annonce à déclarer")
        val next = state.withDeclared(seat)
        return ok(next, listOf(GameEvent.AnnouncementsDeclared(seat, next.declaredAnnouncements(seat))))
    }

    private fun GameState.withDeclared(seat: Seat): GameState = copy(
        announcements = announcements.map {
            if (it.seat == seat && !it.type.isBelote) it.copy(declared = true) else it
        },
    )

    private fun GameState.declaredAnnouncements(seat: Seat): List<Announcement> =
        announcements.filter { it.seat == seat && it.declared && !it.type.isBelote }

    // ---------------------------------------------------------------------------------- Helpers

    private fun ok(state: GameState, events: List<GameEvent>) = ReduceResult.Success(state, events)
    private fun invalid(reason: String) = ReduceResult.Invalid(reason)
}
