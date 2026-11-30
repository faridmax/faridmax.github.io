package com.coinche.protocol.mapper

import com.coinche.domain.engine.GameEvent
import com.coinche.domain.model.BiddingState
import com.coinche.domain.model.Contract
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.PlayedCard
import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Team
import com.coinche.domain.model.TeamScores
import com.coinche.domain.model.Trick

/**
 * Fait pivoter la table pour que le joueur local soit toujours en bas (Sud) — comme à une vraie table,
 * chacun voit son partenaire en face. L'ordre de jeu est conservé (le joueur suivant reste à gauche).
 * Si le joueur est Est ou Ouest, les équipes sont aussi échangées, pour que « Nous » soit toujours son équipe.
 *
 * Purement visuel : le `GameState` pivoté sert à l'affichage, jamais au moteur ni au réseau.
 */
class SeatRotation(val mySeat: Seat) {
    private val shift = mySeat.ordinal
    private val swapTeams = mySeat.team == Team.EAST_WEST

    /** Siège réel → siège affiché. */
    fun toView(seat: Seat): Seat = Seat.entries[Math.floorMod(seat.ordinal - shift, Seat.entries.size)]

    /** Siège affiché → siège réel. */
    fun toReal(seat: Seat): Seat = Seat.entries[Math.floorMod(seat.ordinal + shift, Seat.entries.size)]

    fun team(t: Team): Team = if (swapTeams) t.opponent else t

    fun scores(s: TeamScores): TeamScores = if (swapTeams) TeamScores(s.eastWest, s.northSouth) else s

    fun state(g: GameState): GameState = g.copy(
        phase = phase(g.phase),
        players = g.players.entries.associate { (seat, p) -> toView(seat) to p.copy(seat = toView(seat)) },
        dealer = toView(g.dealer),
        currentSeat = toView(g.currentSeat),
        bidding = g.bidding?.let { b -> BiddingState(toView(b.opener), b.bids.map { it.copy(seat = toView(it.seat)) }) },
        contract = g.contract?.let(::contract),
        currentTrick = g.currentTrick?.let(::trick),
        completedTricks = g.completedTricks.map { it.copy(trick = trick(it.trick), winner = toView(it.winner)) },
        announcements = g.announcements.map { it.copy(seat = toView(it.seat)) },
        scores = scores(g.scores),
        history = g.history.map(::result),
    )

    fun event(e: GameEvent): GameEvent = when (e) {
        is GameEvent.RoundStarted -> e.copy(dealer = toView(e.dealer))
        is GameEvent.BidPlaced -> e.copy(bid = e.bid.copy(seat = toView(e.bid.seat)))
        GameEvent.AllPassed -> e
        is GameEvent.ContractSet -> e.copy(contract = contract(e.contract))
        is GameEvent.AnnouncementsDeclared ->
            e.copy(seat = toView(e.seat), announcements = e.announcements.map { it.copy(seat = toView(it.seat)) })
        is GameEvent.AnnouncementsForfeited ->
            e.copy(seat = toView(e.seat), announcements = e.announcements.map { it.copy(seat = toView(it.seat)) })
        is GameEvent.AnnouncementsCompared -> e.copy(winner = e.winner?.let(::team), points = scores(e.points))
        is GameEvent.CardPlayed -> e.copy(seat = toView(e.seat))
        is GameEvent.BeloteSaid -> e.copy(seat = toView(e.seat))
        is GameEvent.TrickWon -> e.copy(winner = toView(e.winner))
        is GameEvent.RoundEnded -> e.copy(result = result(e.result))
        is GameEvent.GameEnded -> e.copy(winner = team(e.winner), scores = scores(e.scores))
    }

    private fun phase(p: GamePhase): GamePhase = when (p) {
        is GamePhase.TrickCompleted -> GamePhase.TrickCompleted(toView(p.winner))
        is GamePhase.RoundOver -> GamePhase.RoundOver(result(p.result))
        is GamePhase.GameOver -> GamePhase.GameOver(team(p.winner), result(p.lastResult))
        else -> p
    }

    private fun contract(c: Contract) = c.copy(taker = toView(c.taker))

    private fun trick(t: Trick) = Trick(toView(t.leader), t.plays.map { PlayedCard(toView(it.seat), it.card) })

    private fun result(r: RoundResult) = r.copy(
        contract = contract(r.contract),
        cardPoints = scores(r.cardPoints),
        announcementPoints = scores(r.announcementPoints),
        belotePoints = scores(r.belotePoints),
        tricksWon = scores(r.tricksWon),
        capotTeam = r.capotTeam?.let(::team),
        awardedPoints = scores(r.awardedPoints),
    )
}
