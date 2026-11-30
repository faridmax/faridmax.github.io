package com.coinche.protocol.mapper

import com.coinche.domain.engine.GameEvent
import com.coinche.domain.model.Announcement
import com.coinche.domain.model.AnnouncementType
import com.coinche.domain.model.Bid
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.BiddingState
import com.coinche.domain.model.Card
import com.coinche.domain.model.CoincheLevel
import com.coinche.domain.model.CompletedTrick
import com.coinche.domain.model.Contract
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.PlayedCard
import com.coinche.domain.model.Player
import com.coinche.domain.model.PlayerType
import com.coinche.domain.model.Rank
import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import com.coinche.domain.model.Team
import com.coinche.domain.model.TeamScores
import com.coinche.domain.model.Trick
import com.coinche.protocol.dto.AnnouncementDto
import com.coinche.protocol.dto.BidDto
import com.coinche.protocol.dto.BiddingDto
import com.coinche.protocol.dto.CompletedTrickDto
import com.coinche.protocol.dto.ContractDto
import com.coinche.protocol.dto.EventDto
import com.coinche.protocol.dto.HandDto
import com.coinche.protocol.dto.PlayDto
import com.coinche.protocol.dto.PublicStateDto
import com.coinche.protocol.dto.RoundResultDto
import com.coinche.protocol.dto.SeatDto
import com.coinche.protocol.dto.TeamScoresDto
import com.coinche.protocol.dto.TrickDto

/**
 * Conversion entre le [GameState] du domaine et sa forme réseau, découpée en deux :
 * - [PublicStateDto] : ce que les 4 joueurs voient (aucune carte en main, aucune annonce non déclarée) ;
 * - [HandDto] par siège : la main et les annonces encore secrètes de ce siège.
 *
 * Deux sens de lecture :
 * - [fromServer] (arbitre) : public + les 4 mains → `GameState` COMPLET, rejouable par `GameReducer` ;
 * - [fromClient] (téléphone) : public + SA main → `GameState` MASQUÉ, pour l'affichage uniquement.
 */
object GameStateMapper {

    /**
     * Carte de remplacement pour les mains adverses vues par un client : seul leur NOMBRE est connu.
     * L'interface n'en affiche que le dos. Un `GameState` qui en contient ne doit jamais entrer dans `GameReducer`.
     */
    val MASKED_CARD: Card = Card(Suit.CLUBS, Rank.SEVEN)

    // =========================================================================================== Domaine → DTO

    /** Partie publique de l'état. [events] : événements produits par la dernière action (animations côté client). */
    fun toPublic(
        state: GameState,
        stateVersion: Long,
        updatedAt: Long = 0,
        turnStartedAt: Long = 0,
        events: List<GameEvent> = emptyList(),
    ): PublicStateDto {
        val phase = state.phase
        return PublicStateDto(
            stateVersion = stateVersion,
            updatedAt = updatedAt,
            turnStartedAt = turnStartedAt,
            phase = phaseCode(phase),
            trickWinner = (phase as? GamePhase.TrickCompleted)?.winner?.name,
            gameWinner = (phase as? GamePhase.GameOver)?.winner?.name,
            dealer = state.dealer.name,
            currentSeat = state.currentSeat.name,
            roundNumber = state.roundNumber,
            handCounts = Seat.entries.associate { it.name to state.hand(it).size },
            bidding = state.bidding?.let { BiddingDto(it.opener.name, it.bids.map(::bidDto)) },
            contract = state.contract?.let(::contractDto),
            currentTrick = state.currentTrick?.let(::trickDto),
            completedTricks = state.completedTricks.map(::completedTrickDto),
            announcements = state.announcements.withIndex()
                .filter { (_, a) -> isPublic(a) }
                .map { (i, a) -> announcementDto(a, i) },
            scores = scoresDto(state.scores),
            lastResult = when (phase) {
                is GamePhase.RoundOver -> resultDto(phase.result)
                is GamePhase.GameOver -> resultDto(phase.lastResult)
                else -> null
            },
            history = state.history.map(::resultDto),
            rules = RoomMapper.rulesDto(state.rules),
            lastEvents = events.map(::eventDto),
        )
    }

    /** Mains privées, une par siège (clé = nom du siège), avec les annonces encore secrètes de chacun. */
    fun toHands(state: GameState): Map<String, HandDto> = Seat.entries.associate { seat ->
        seat.name to HandDto(
            cards = state.hand(seat).map(CardCodec::encode),
            announcements = state.announcements.withIndex()
                .filter { (_, a) -> a.seat == seat && !isPublic(a) }
                .map { (i, a) -> announcementDto(a, i) },
        )
    }

    /** Une annonce devient publique quand elle est déclarée ; la Belote reste secrète jusqu'au bilan. */
    private fun isPublic(a: Announcement) = a.declared && !a.type.isBelote

    // =========================================================================================== DTO → Domaine

    /** Arbitre : reconstitue l'état COMPLET (les 4 mains), identique à celui qui a été écrit. */
    fun fromServer(
        public: PublicStateDto,
        seats: Map<String, SeatDto>,
        hands: Map<String, HandDto>,
    ): GameState {
        val players = Seat.entries.associateWith { seat ->
            val seatDto = seats[seat.name]
            Player(
                seat = seat,
                name = seatDto?.name?.takeIf { it.isNotBlank() } ?: seat.label,
                type = if (seatDto?.botControlled == true) PlayerType.BOT else PlayerType.HUMAN,
                hand = hands[seat.name]?.cards.orEmpty().map(CardCodec::decode),
            )
        }
        val announcements = public.announcements + hands.values.flatMap { it.announcements }
        return baseState(public, players, announcements)
    }

    /**
     * Client : vue MASQUÉE de [mySeat] — sa main réelle et ses annonces secrètes ; pour les autres,
     * `handCounts` cartes [MASKED_CARD] et le type [PlayerType.REMOTE] (ou BOT). [mySeat] = null : spectateur.
     */
    fun fromClient(
        public: PublicStateDto,
        seats: Map<String, SeatDto>,
        mySeat: Seat?,
        myHand: HandDto?,
    ): GameState {
        val players = Seat.entries.associateWith { seat ->
            val seatDto = seats[seat.name]
            val name = seatDto?.name?.takeIf { it.isNotBlank() } ?: seat.label
            if (seat == mySeat) {
                Player(seat, name, PlayerType.HUMAN, myHand?.cards.orEmpty().map(CardCodec::decode))
            } else {
                Player(
                    seat = seat,
                    name = name,
                    type = if (seatDto?.botControlled == true) PlayerType.BOT else PlayerType.REMOTE,
                    hand = List(public.handCounts[seat.name] ?: 0) { MASKED_CARD },
                )
            }
        }
        val announcements = public.announcements + myHand?.announcements.orEmpty()
        return baseState(public, players, announcements)
    }

    /** Événements de la dernière écriture, pour les animations du client. */
    fun eventsFrom(public: PublicStateDto): List<GameEvent> = public.lastEvents.map { event(it, public) }

    private fun baseState(
        public: PublicStateDto,
        players: Map<Seat, Player>,
        announcements: List<AnnouncementDto>,
    ) = GameState(
        phase = phase(public),
        players = players,
        rules = RoomMapper.rules(public.rules),
        dealer = seat(public.dealer),
        currentSeat = seat(public.currentSeat),
        bidding = public.bidding?.let { BiddingState(seat(it.opener), it.bids.map(::bid)) },
        contract = public.contract?.let(::contract),
        currentTrick = public.currentTrick?.let(::trick),
        completedTricks = public.completedTricks.map(::completedTrick),
        announcements = announcements.sortedBy { it.order }.map(::announcement),
        roundNumber = public.roundNumber,
        scores = scores(public.scores),
        history = public.history.map(::result),
    )

    // =========================================================================================== Phases

    private fun phaseCode(phase: GamePhase): String = when (phase) {
        GamePhase.NotStarted -> "NOT_STARTED"
        GamePhase.Bidding -> "BIDDING"
        GamePhase.Redeal -> "REDEAL"
        GamePhase.Playing -> "PLAYING"
        is GamePhase.TrickCompleted -> "TRICK_COMPLETED"
        is GamePhase.RoundOver -> "ROUND_OVER"
        is GamePhase.GameOver -> "GAME_OVER"
    }

    private fun phase(dto: PublicStateDto): GamePhase = when (dto.phase) {
        "NOT_STARTED" -> GamePhase.NotStarted
        "BIDDING" -> GamePhase.Bidding
        "REDEAL" -> GamePhase.Redeal
        "PLAYING" -> GamePhase.Playing
        "TRICK_COMPLETED" -> GamePhase.TrickCompleted(seat(dto.trickWinner))
        "ROUND_OVER" -> GamePhase.RoundOver(result(required(dto.lastResult, "lastResult")))
        "GAME_OVER" -> GamePhase.GameOver(team(dto.gameWinner), result(required(dto.lastResult, "lastResult")))
        else -> throw ProtocolException("Phase inconnue : « ${dto.phase} »")
    }

    // =========================================================================================== Briques

    /** Nom de siège réseau → [Seat] (ProtocolException si invalide). */
    fun seat(name: String?): Seat = enumOf(name, "siège")
    private fun team(name: String?): Team = enumOf(name, "équipe")
    private fun <T : Any> required(value: T?, field: String): T = value ?: throw ProtocolException("Champ manquant : $field")

    internal fun bidActionDto(action: BidAction): Triple<String, String?, String?> = when (action) {
        BidAction.Pass -> Triple("PASS", null, null)
        is BidAction.Take -> Triple("TAKE", action.level.name, CardCodec.encodeMode(action.trumpMode))
        BidAction.Coinche -> Triple("COINCHE", null, null)
        BidAction.Surcoinche -> Triple("SURCOINCHE", null, null)
    }

    internal fun bidAction(type: String?, level: String?, mode: String?): BidAction = when (type) {
        "PASS" -> BidAction.Pass
        "TAKE" -> BidAction.Take(enumOf<ContractLevel>(level, "palier"), CardCodec.decodeMode(required(mode, "mode")))
        "COINCHE" -> BidAction.Coinche
        "SURCOINCHE" -> BidAction.Surcoinche
        else -> throw ProtocolException("Enchère inconnue : « $type »")
    }

    private fun bidDto(bid: Bid): BidDto {
        val (type, level, mode) = bidActionDto(bid.action)
        return BidDto(seat = bid.seat.name, type = type, level = level, mode = mode)
    }

    private fun bid(dto: BidDto) = Bid(seat(dto.seat), bidAction(dto.type, dto.level, dto.mode))

    private fun contractDto(c: Contract) =
        ContractDto(taker = c.taker.name, level = c.level.name, mode = CardCodec.encodeMode(c.trumpMode), coinche = c.coincheLevel.name)

    private fun contract(dto: ContractDto) = Contract(
        taker = seat(dto.taker),
        level = enumOf(dto.level, "palier"),
        trumpMode = CardCodec.decodeMode(dto.mode),
        coincheLevel = enumOf<CoincheLevel>(dto.coinche, "coinche"),
    )

    private fun playDto(p: PlayedCard) = PlayDto(p.seat.name, CardCodec.encode(p.card))
    private fun play(dto: PlayDto) = PlayedCard(seat(dto.seat), CardCodec.decode(dto.card))

    private fun trickDto(t: Trick) = TrickDto(t.leader.name, t.plays.map(::playDto))
    private fun trick(dto: TrickDto) = Trick(seat(dto.leader), dto.plays.map(::play))

    private fun completedTrickDto(c: CompletedTrick) = CompletedTrickDto(
        leader = c.trick.leader.name,
        plays = c.trick.plays.map(::playDto),
        winner = c.winner.name,
        points = c.points,
        lastTrick = c.isLast,
    )

    private fun completedTrick(dto: CompletedTrickDto) = CompletedTrick(
        trick = Trick(seat(dto.leader), dto.plays.map(::play)),
        winner = seat(dto.winner),
        points = dto.points,
        isLast = dto.lastTrick,
    )

    private fun announcementDto(a: Announcement, order: Int) = AnnouncementDto(
        seat = a.seat.name,
        type = a.type.name,
        cards = a.cards.map(CardCodec::encode),
        declared = a.declared,
        order = order,
    )

    private fun announcement(dto: AnnouncementDto) = Announcement(
        seat = seat(dto.seat),
        type = enumOf<AnnouncementType>(dto.type, "annonce"),
        cards = dto.cards.map(CardCodec::decode),
        declared = dto.declared,
    )

    private fun scoresDto(s: TeamScores) = TeamScoresDto(s.northSouth, s.eastWest)
    private fun scores(dto: TeamScoresDto) = TeamScores(dto.ns, dto.ew)

    private fun resultDto(r: RoundResult) = RoundResultDto(
        contract = contractDto(r.contract),
        cardPoints = scoresDto(r.cardPoints),
        announcementPoints = scoresDto(r.announcementPoints),
        belotePoints = scoresDto(r.belotePoints),
        tricksWon = scoresDto(r.tricksWon),
        capotTeam = r.capotTeam?.name,
        contractMade = r.contractMade,
        awardedPoints = scoresDto(r.awardedPoints),
    )

    private fun result(dto: RoundResultDto) = RoundResult(
        contract = contract(dto.contract),
        cardPoints = scores(dto.cardPoints),
        announcementPoints = scores(dto.announcementPoints),
        belotePoints = scores(dto.belotePoints),
        tricksWon = scores(dto.tricksWon),
        capotTeam = dto.capotTeam?.let(::team),
        contractMade = dto.contractMade,
        awardedPoints = scores(dto.awardedPoints),
    )

    // =========================================================================================== Événements

    private fun eventDto(e: GameEvent): EventDto = when (e) {
        is GameEvent.RoundStarted -> EventDto("ROUND_STARTED", seat = e.dealer.name, value = e.roundNumber)
        is GameEvent.BidPlaced -> EventDto("BID_PLACED", seat = e.bid.seat.name, bid = bidDto(e.bid))
        GameEvent.AllPassed -> EventDto("ALL_PASSED")
        is GameEvent.ContractSet -> EventDto("CONTRACT_SET", contract = contractDto(e.contract))
        is GameEvent.AnnouncementsDeclared -> EventDto(
            "ANNOUNCEMENTS_DECLARED", seat = e.seat.name,
            announcements = e.announcements.mapIndexed { i, a -> announcementDto(a, i) },
        )
        // Les cartes d'une annonce oubliée restent secrètes : on ne publie que le siège.
        is GameEvent.AnnouncementsForfeited -> EventDto("ANNOUNCEMENTS_FORFEITED", seat = e.seat.name)
        is GameEvent.AnnouncementsCompared -> EventDto("ANNOUNCEMENTS_COMPARED", team = e.winner?.name, points = scoresDto(e.points))
        is GameEvent.CardPlayed -> EventDto("CARD_PLAYED", seat = e.seat.name, card = CardCodec.encode(e.card))
        is GameEvent.BeloteSaid -> EventDto("BELOTE_SAID", seat = e.seat.name, flag = e.isRebelote)
        is GameEvent.TrickWon -> EventDto("TRICK_WON", seat = e.winner.name, value = e.points, flag = e.isLast)
        is GameEvent.RoundEnded -> EventDto("ROUND_ENDED")
        is GameEvent.GameEnded -> EventDto("GAME_ENDED", team = e.winner.name, points = scoresDto(e.scores))
    }

    private fun event(dto: EventDto, public: PublicStateDto): GameEvent = when (dto.type) {
        "ROUND_STARTED" -> GameEvent.RoundStarted(required(dto.value, "value"), seat(dto.seat))
        "BID_PLACED" -> GameEvent.BidPlaced(bid(required(dto.bid, "bid")))
        "ALL_PASSED" -> GameEvent.AllPassed
        "CONTRACT_SET" -> GameEvent.ContractSet(contract(required(dto.contract, "contract")))
        "ANNOUNCEMENTS_DECLARED" -> GameEvent.AnnouncementsDeclared(seat(dto.seat), dto.announcements.orEmpty().map(::announcement))
        "ANNOUNCEMENTS_FORFEITED" -> GameEvent.AnnouncementsForfeited(seat(dto.seat), emptyList())
        "ANNOUNCEMENTS_COMPARED" -> GameEvent.AnnouncementsCompared(dto.team?.let(::team), scores(required(dto.points, "points")))
        "CARD_PLAYED" -> GameEvent.CardPlayed(seat(dto.seat), CardCodec.decode(required(dto.card, "card")))
        "BELOTE_SAID" -> GameEvent.BeloteSaid(seat(dto.seat), dto.flag == true)
        "TRICK_WON" -> GameEvent.TrickWon(seat(dto.seat), required(dto.value, "value"), dto.flag == true)
        "ROUND_ENDED" -> GameEvent.RoundEnded(result(required(public.lastResult, "lastResult")))
        "GAME_ENDED" -> GameEvent.GameEnded(team(dto.team), scores(required(dto.points, "points")))
        else -> throw ProtocolException("Événement inconnu : « ${dto.type} »")
    }
}
