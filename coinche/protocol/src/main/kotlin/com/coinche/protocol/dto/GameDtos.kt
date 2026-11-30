package com.coinche.protocol.dto

/*
 * DTO de l'état de jeu.
 * - [PublicStateDto] (rooms/{code}/public) : tout ce que les 4 joueurs ont le droit de voir.
 * - [HandDto] (hands/{code}/{siège}) : la main d'UN siège et ses annonces non encore montrées.
 * Cartes codées sur 2 caractères (CardCodec) : hauteur 7 8 9 T J Q K A + couleur H D S C.
 * Modes : H D S C, SA, TA. Sièges et équipes : noms d'énumération (SOUTH…, NORTH_SOUTH…).
 */

data class PublicStateDto(
    /** +1 à chaque écriture de l'arbitre ; les actions client doivent porter la version courante. */
    var stateVersion: Long = 0,
    var updatedAt: Long = 0,
    /** Début du tour courant (délai d'inactivité → l'arbitre joue pour le joueur). */
    var turnStartedAt: Long = 0,
    /** NOT_STARTED | BIDDING | REDEAL | PLAYING | TRICK_COMPLETED | ROUND_OVER | GAME_OVER */
    var phase: String = "NOT_STARTED",
    var trickWinner: String? = null,
    var gameWinner: String? = null,
    var dealer: String = "EAST",
    var currentSeat: String = "SOUTH",
    var roundNumber: Int = 0,
    /** Nombre de cartes en main par siège (les cartes elles-mêmes restent privées). */
    var handCounts: Map<String, Int> = emptyMap(),
    var bidding: BiddingDto? = null,
    var contract: ContractDto? = null,
    var currentTrick: TrickDto? = null,
    var completedTricks: List<CompletedTrickDto> = emptyList(),
    /** Annonces DÉCLARÉES (montrées à la table) ; Belote et annonces non déclarées restent dans les mains. */
    var announcements: List<AnnouncementDto> = emptyList(),
    var scores: TeamScoresDto = TeamScoresDto(),
    /** Bilan de la donne qui vient de se terminer (phases ROUND_OVER / GAME_OVER). */
    var lastResult: RoundResultDto? = null,
    var history: List<RoundResultDto> = emptyList(),
    var rules: RulesDto = RulesDto(),
    /** Événements produits par la dernière écriture (animations, bulles, sons côté client). */
    var lastEvents: List<EventDto> = emptyList(),
)

data class BiddingDto(
    var opener: String = "SOUTH",
    var bids: List<BidDto> = emptyList(),
)

/** type : PASS | TAKE | COINCHE | SURCOINCHE ; level et mode seulement pour TAKE. */
data class BidDto(
    var seat: String = "",
    var type: String = "PASS",
    var level: String? = null,
    var mode: String? = null,
)

data class ContractDto(
    var taker: String = "",
    var level: String = "L80",
    var mode: String = "H",
    /** NONE | COINCHED | SURCOINCHED */
    var coinche: String = "NONE",
)

data class PlayDto(
    var seat: String = "",
    var card: String = "",
)

data class TrickDto(
    var leader: String = "",
    var plays: List<PlayDto> = emptyList(),
)

data class CompletedTrickDto(
    var leader: String = "",
    var plays: List<PlayDto> = emptyList(),
    var winner: String = "",
    var points: Int = 0,
    var lastTrick: Boolean = false,
)

/** [order] = position dans la liste complète des annonces de la donne, pour la reconstituer à l'identique. */
data class AnnouncementDto(
    var seat: String = "",
    var type: String = "",
    var cards: List<String> = emptyList(),
    var declared: Boolean = false,
    var order: Int = 0,
)

data class TeamScoresDto(
    var ns: Int = 0,
    var ew: Int = 0,
)

data class RoundResultDto(
    var contract: ContractDto = ContractDto(),
    var cardPoints: TeamScoresDto = TeamScoresDto(),
    var announcementPoints: TeamScoresDto = TeamScoresDto(),
    var belotePoints: TeamScoresDto = TeamScoresDto(),
    var tricksWon: TeamScoresDto = TeamScoresDto(),
    var capotTeam: String? = null,
    var contractMade: Boolean = false,
    var awardedPoints: TeamScoresDto = TeamScoresDto(),
)

/**
 * Événement de jeu public (miroir de GameEvent). Champs utilisés selon [type] :
 * ROUND_STARTED (value = n° de donne, seat = donneur), BID_PLACED (bid), ALL_PASSED,
 * CONTRACT_SET (contract), ANNOUNCEMENTS_DECLARED (seat, announcements), ANNOUNCEMENTS_FORFEITED (seat — sans les
 * cartes, qui restent secrètes), ANNOUNCEMENTS_COMPARED (team, points), CARD_PLAYED (seat, card),
 * BELOTE_SAID (seat, flag = rebelote), TRICK_WON (seat, value = points, flag = dernier pli),
 * ROUND_ENDED (le bilan est dans PublicStateDto.lastResult), GAME_ENDED (team, points = scores).
 */
data class EventDto(
    var type: String = "",
    var seat: String? = null,
    var card: String? = null,
    var bid: BidDto? = null,
    var contract: ContractDto? = null,
    var announcements: List<AnnouncementDto>? = null,
    var team: String? = null,
    var points: TeamScoresDto? = null,
    var value: Int? = null,
    var flag: Boolean? = null,
)

/** hands/{code}/{siège} — PRIVÉ : lisible par le seul uid assis à ce siège, écrit par l'arbitre. */
data class HandDto(
    var cards: List<String> = emptyList(),
    /** Annonces de ce siège qui ne sont pas (encore) publiques : non déclarées, et la Belote. */
    var announcements: List<AnnouncementDto> = emptyList(),
)
