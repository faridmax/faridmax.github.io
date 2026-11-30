package com.coinche.protocol.mapper

import com.coinche.domain.multiplayer.MultiplayerError
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomState
import com.coinche.domain.multiplayer.RoomStatus
import com.coinche.protocol.dto.HandDto
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.MetaDto
import com.coinche.protocol.dto.PresenceDto
import com.coinche.protocol.dto.PublicStateDto
import com.coinche.protocol.dto.RejectionDto
import com.coinche.protocol.dto.SeatDto

/**
 * Côté client : assemble les morceaux lus en temps réel (salon, état public, SA main, présence)
 * en un [RoomState] pour l'écran. Pure et testable : le repository Firebase ne fait que fournir les DTO.
 */
object RoomStateAssembler {

    fun assemble(
        code: RoomCode,
        me: PlayerId,
        meta: MetaDto?,
        seats: Map<String, SeatDto>,
        members: Map<String, MemberDto>,
        presence: Map<String, PresenceDto>,
        public: PublicStateDto?,
        myHand: HandDto?,
        rejections: Map<String, RejectionDto> = emptyMap(),
    ): RoomState {
        if (meta == null) return RoomState.Closed(MultiplayerError.RoomNotFound(code))
        val room = RoomMapper.room(code, meta, seats, members, presence)
        val mySeat = room.seatOf(me)
        return when (room.status) {
            RoomStatus.LOBBY -> RoomState.Lobby(room, me)
            // Entre le passage en PLAYING et la première distribution, on reste sur l'écran d'attente.
            RoomStatus.PLAYING -> if (public == null) {
                RoomState.Lobby(room, me)
            } else {
                RoomState.InGame(
                    room = room,
                    me = me,
                    mySeat = mySeat,
                    game = GameStateMapper.fromClient(public, seats, mySeat, myHand),
                    stateVersion = public.stateVersion,
                    lastEvents = GameStateMapper.eventsFrom(public),
                    rejection = mySeat
                        ?.let { rejections[it.name] }
                        ?.takeIf { it.stateVersion == public.stateVersion }
                        ?.reason,
                )
            }
            RoomStatus.FINISHED -> if (public == null) {
                RoomState.Closed(MultiplayerError.Rejected("Partie terminée"))
            } else {
                RoomState.Finished(room, GameStateMapper.fromClient(public, seats, mySeat, myHand))
            }
            RoomStatus.ABANDONED -> RoomState.Closed(MultiplayerError.Rejected("Le salon a été fermé"))
        }
    }
}
