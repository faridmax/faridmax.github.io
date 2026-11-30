package com.coinche.protocol.mapper

import com.coinche.domain.engine.GameAction
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.GameState
import com.coinche.domain.model.PlayerType
import com.coinche.domain.model.Seat
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.Room
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomMember
import com.coinche.domain.multiplayer.RoomStatus
import com.coinche.domain.multiplayer.SeatOccupant
import com.coinche.domain.rules.GameRules
import com.coinche.domain.rules.ScoringMode
import com.coinche.protocol.dto.ActionDto
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.MetaDto
import com.coinche.protocol.dto.PresenceDto
import com.coinche.protocol.dto.RulesDto
import com.coinche.protocol.dto.SeatDto

/** Salon (meta, membres, sièges, présence), règles, et intentions de jeu envoyées par les clients. */
object RoomMapper {

    // =========================================================================================== Règles

    fun rulesDto(r: GameRules) = RulesDto(
        targetScore = r.targetScore,
        scoringMode = r.scoringMode.name,
        announcementsEnabled = r.announcementsEnabled,
        autoDeclareAnnouncements = r.autoDeclareAnnouncements,
        beloteInAllTrump = r.beloteInAllTrump,
        allowOverbidAfterCoinche = r.allowOverbidAfterCoinche,
        partnerMasterFreesPlayer = r.partnerMasterFreesPlayer,
    )

    fun rules(dto: RulesDto) = GameRules(
        targetScore = dto.targetScore,
        scoringMode = enumOf<ScoringMode>(dto.scoringMode, "mode de comptage"),
        announcementsEnabled = dto.announcementsEnabled,
        autoDeclareAnnouncements = dto.autoDeclareAnnouncements,
        beloteInAllTrump = dto.beloteInAllTrump,
        allowOverbidAfterCoinche = dto.allowOverbidAfterCoinche,
        partnerMasterFreesPlayer = dto.partnerMasterFreesPlayer,
    )

    // =========================================================================================== Salon

    /** Création d'un salon par l'hôte (status LOBBY imposé par les règles de sécurité). */
    fun newMeta(code: RoomCode, host: PlayerId, rules: GameRules, now: Long) =
        MetaDto(code = code.value, hostUid = host.value, status = RoomStatus.LOBBY.name, createdAt = now, rules = rulesDto(rules))

    fun room(
        code: RoomCode,
        meta: MetaDto,
        seats: Map<String, SeatDto>,
        members: Map<String, MemberDto>,
        presence: Map<String, PresenceDto>,
    ) = Room(
        code = code,
        hostId = PlayerId(meta.hostUid),
        status = enumOf<RoomStatus>(meta.status, "statut du salon"),
        rules = rules(meta.rules),
        seats = seats.entries.associate { (name, dto) ->
            GameStateMapper.seat(name) to SeatOccupant(
                playerId = dto.uid?.let(::PlayerId),
                name = dto.name,
                isBot = dto.botControlled,
                connected = dto.connected,
            )
        },
        members = members.entries
            .sortedBy { it.value.joinedAt }
            .map { (uid, dto) -> RoomMember(PlayerId(uid), dto.name, online = presence[uid]?.online == true) },
    )

    /** Siège pris par un joueur en lobby. */
    fun claimSeat(player: PlayerId, name: String, now: Long) =
        SeatDto(uid = player.value, name = name, botControlled = false, connected = true, claimedAt = now)

    /**
     * Sièges correspondant à un état local (bots = sièges BOT, humains = les autres).
     * Utile à l'arbitre au lancement et aux tests ; [uids] associe les humains à leur compte.
     */
    fun seatsFor(state: GameState, uids: Map<Seat, PlayerId> = emptyMap()): Map<String, SeatDto> =
        state.players.entries.associate { (seat, player) ->
            seat.name to SeatDto(
                uid = uids[seat]?.value,
                name = player.name,
                botControlled = player.type == PlayerType.BOT,
                connected = player.type != PlayerType.BOT,
            )
        }

    // =========================================================================================== Intentions (client → arbitre)

    fun startAction(host: PlayerId, fillWithBots: Boolean, now: Long) =
        ActionDto(uid = host.value, type = ActionDto.START, createdAt = now, fillWithBots = fillWithBots)

    fun bidAction(player: PlayerId, seat: Seat, stateVersion: Long, action: BidAction, now: Long): ActionDto {
        val (type, level, mode) = GameStateMapper.bidActionDto(action)
        return ActionDto(
            uid = player.value, type = ActionDto.BID, seat = seat.name, stateVersion = stateVersion, createdAt = now,
            bidType = type, level = level, mode = mode,
        )
    }

    fun playAction(player: PlayerId, seat: Seat, stateVersion: Long, card: Card, now: Long) = ActionDto(
        uid = player.value, type = ActionDto.PLAY, seat = seat.name, stateVersion = stateVersion, createdAt = now,
        card = CardCodec.encode(card),
    )

    fun declareAction(player: PlayerId, seat: Seat, stateVersion: Long, now: Long) = ActionDto(
        uid = player.value, type = ActionDto.DECLARE, seat = seat.name, stateVersion = stateVersion, createdAt = now,
    )

    /**
     * Arbitre : intention → action du moteur. `START` n'est pas une action de jeu (l'arbitre distribue lui-même),
     * d'où `null`. Toute donnée invalide lève une [ProtocolException] : l'action est alors rejetée.
     */
    fun toGameAction(dto: ActionDto): GameAction? {
        if (dto.type == ActionDto.START) return null
        val seat = GameStateMapper.seat(dto.seat)
        return when (dto.type) {
            ActionDto.BID -> GameAction.PlaceBid(seat, GameStateMapper.bidAction(dto.bidType, dto.level, dto.mode))
            ActionDto.PLAY -> GameAction.PlayCard(
                seat, CardCodec.decode(dto.card ?: throw ProtocolException("Carte manquante")),
            )
            ActionDto.DECLARE -> GameAction.DeclareAnnouncements(seat)
            else -> throw ProtocolException("Action inconnue : « ${dto.type} »")
        }
    }
}
