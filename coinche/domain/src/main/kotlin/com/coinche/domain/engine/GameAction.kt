package com.coinche.domain.engine

import com.coinche.domain.model.Announcement
import com.coinche.domain.model.Bid
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.Contract
import com.coinche.domain.model.GameState
import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Team
import com.coinche.domain.model.TeamScores

/** Entrées de la machine à états. Toutes sont déterministes (le paquet mélangé est fourni par l'appelant). */
sealed interface GameAction {
    /** Distribue [deck] (32 cartes, dans l'ordre) : début de partie, redistribution ou donne suivante. */
    data class StartRound(val deck: List<Card>) : GameAction
    data class PlaceBid(val seat: Seat, val action: BidAction) : GameAction
    data class PlayCard(val seat: Seat, val card: Card) : GameAction

    /** Le joueur déclare ses annonces (au premier pli, avant de poser sa carte). */
    data class DeclareAnnouncements(val seat: Seat) : GameAction

    /** Ramasse le pli complet (déclenché après l'animation). */
    data object CollectTrick : GameAction
}

/** Sorties « ponctuelles » de la machine à états : sons, bulles, animations. */
sealed interface GameEvent {
    data class RoundStarted(val roundNumber: Int, val dealer: Seat) : GameEvent
    data class BidPlaced(val bid: Bid) : GameEvent
    data object AllPassed : GameEvent
    data class ContractSet(val contract: Contract) : GameEvent
    /** Un joueur montre ses annonces (toutes du même joueur). */
    data class AnnouncementsDeclared(val seat: Seat, val announcements: List<Announcement>) : GameEvent

    /** Le joueur a posé sa première carte sans déclarer : ses annonces sont perdues. */
    data class AnnouncementsForfeited(val seat: Seat, val announcements: List<Announcement>) : GameEvent

    /** Fin du premier pli : seule l'équipe à la meilleure annonce marque les siennes. */
    data class AnnouncementsCompared(val winner: Team?, val points: TeamScores) : GameEvent
    data class CardPlayed(val seat: Seat, val card: Card) : GameEvent
    data class BeloteSaid(val seat: Seat, val isRebelote: Boolean) : GameEvent
    data class TrickWon(val winner: Seat, val points: Int, val isLast: Boolean) : GameEvent
    data class RoundEnded(val result: RoundResult) : GameEvent
    data class GameEnded(val winner: Team, val scores: TeamScores) : GameEvent
}

sealed interface ReduceResult {
    data class Success(val state: GameState, val events: List<GameEvent>) : ReduceResult
    data class Invalid(val reason: String) : ReduceResult
}
