package com.coinche.referee

import com.coinche.domain.ai.BotLevel
import com.coinche.domain.ai.BotNames
import com.coinche.domain.ai.CoincheBot
import com.coinche.domain.engine.viewFor
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.Seat
import com.coinche.domain.multiplayer.PlayerId
import com.coinche.domain.multiplayer.RoomCode
import com.coinche.domain.multiplayer.RoomStatus
import com.coinche.domain.rules.GameRules
import com.coinche.protocol.DbPaths
import com.coinche.protocol.dto.ActionDto
import com.coinche.protocol.dto.MemberDto
import com.coinche.protocol.dto.PresenceDto
import com.coinche.protocol.mapper.CardCodec
import com.coinche.protocol.mapper.GameStateMapper
import com.coinche.protocol.mapper.RoomMapper
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Salon « COIN42 » : Farid (hôte, Sud) et Julie (Nord) contre deux bots (Est, Ouest).
 * L'horloge est simulée : les attentes de l'arbitre avancent le temps au lieu de dormir.
 */
class RefereeTest {

    private val code = RoomCode("COIN42")
    private val farid = PlayerId("uidA")
    private val julie = PlayerId("uidB")
    private val uidOf = mapOf(Seat.SOUTH to farid, Seat.NORTH to julie)
    private var now = 1_000_000L
    private val timing = RefereeTiming()

    private val store = InMemoryRefereeStore(code).apply {
        meta = RoomMapper.newMeta(code, farid, GameRules(targetScore = 500), now)
        members["uidA"] = MemberDto("Farid", now)
        members["uidB"] = MemberDto("Julie", now)
        seats["SOUTH"] = RoomMapper.claimSeat(farid, "Farid", now)
        seats["NORTH"] = RoomMapper.claimSeat(julie, "Julie", now)
        presence["uidA"] = PresenceDto(online = true, lastChanged = now)
        presence["uidB"] = PresenceDto(online = true, lastChanged = now)
    }
    private val referee = Referee(
        store, RefereeCore(Random(7), BotLevel.EXPERT, timing), timing,
        clock = { now }, sleeper = { now += it },
    )
    private val clientBot = CoincheBot(BotLevel.EXPERT, Random(11))

    private fun submit(key: String, action: ActionDto) {
        store.actions[key] = action
        referee.drain(code)
    }

    private fun start() = submit(DbPaths.START_ACTION_KEY, RoomMapper.startAction(farid, fillWithBots = true, now))

    private val public get() = assertNotNull(store.public)

    /** Siège humain qui doit jouer maintenant, ou null. */
    private fun humanToPlay(): Seat? {
        val p = store.public ?: return null
        if (p.phase != "BIDDING" && p.phase != "PLAYING") return null
        val seat = Seat.valueOf(p.currentSeat)
        return seat.takeIf { uidOf.containsKey(it) && store.seats.getValue(it.name).botControlled.not() }
    }

    /** Un « client » joue pour [seat] : il ne voit que SA vue masquée, comme sur le téléphone. */
    private fun playAsClient(seat: Seat) {
        val view = GameStateMapper.fromClient(public, store.seats, seat, store.hands[seat.name])
        val me = uidOf.getValue(seat)
        if (view.phase == GamePhase.Playing && view.pendingAnnouncements(seat).isNotEmpty()) {
            val v = public.stateVersion
            submit(DbPaths.actionKey(v, seat), RoomMapper.declareAction(me, seat, v, now))
        }
        val fresh = GameStateMapper.fromClient(public, store.seats, seat, store.hands[seat.name])
        val v = public.stateVersion
        val action = if (fresh.phase == GamePhase.Bidding) {
            RoomMapper.bidAction(me, seat, v, clientBot.chooseBid(fresh.viewFor(seat)), now)
        } else {
            RoomMapper.playAction(me, seat, v, clientBot.chooseCard(fresh.viewFor(seat)), now)
        }
        submit(DbPaths.actionKey(v, seat), action)
    }

    @Test
    fun `lancement - bots sur les places vides, donne distribuee, mains privees`() {
        start()
        assertEquals(RoomStatus.PLAYING.name, store.meta?.status)
        assertTrue(store.seats.getValue("EAST").botControlled && store.seats.getValue("WEST").botControlled)
        assertEquals("Farid", store.seats.getValue("SOUTH").name)
        assertTrue(listOf("EAST", "WEST").all { BotNames.isKnown(store.seats.getValue(it).name) })
        // Donneur Est → Sud (humain) ouvre : l'arbitre s'arrête et attend Farid.
        assertEquals("BIDDING", public.phase)
        assertEquals(Seat.SOUTH, humanToPlay())
        Seat.entries.forEach { assertEquals(8, store.hands.getValue(it.name).cards.size) }
        assertEquals(32, store.hands.values.flatMap { it.cards }.toSet().size)
        assertTrue(store.actions.isEmpty())
    }

    @Test
    fun `jetons - mise au lancement, refus sans jeton`() {
        store.tokens["uidA"] = 50
        store.tokens["uidB"] = 0
        start()
        assertEquals(RoomStatus.LOBBY.name, store.meta?.status)
        assertEquals(50, store.tokens["uidA"])

        store.tokens["uidB"] = 1
        start()
        assertEquals(RoomStatus.PLAYING.name, store.meta?.status)
        assertEquals(4, store.meta?.pot)
        assertEquals(mapOf("uidA" to 49, "uidB" to 0), store.tokens.toMap())
    }

    @Test
    fun `lancement par un autre que l'hote - ignore`() {
        submit(DbPaths.START_ACTION_KEY, RoomMapper.startAction(julie, fillWithBots = true, now))
        assertEquals(RoomStatus.LOBBY.name, store.meta?.status)
        assertTrue(store.actions.isEmpty())
    }

    @Test
    fun `anti-triche - hors tour, siege d'un autre, etat perime, carte illegale`() {
        start()
        val v = public.stateVersion

        // Nord tente de parler alors que c'est à Sud
        submit(DbPaths.actionKey(v, Seat.NORTH), RoomMapper.bidAction(julie, Seat.NORTH, v, BidAction.Pass, now))
        assertEquals(v, public.stateVersion)
        assertTrue(store.rejections.getValue("NORTH").reason.contains("Ce n'est pas"))

        // Julie tente de jouer à la place de Farid
        submit(DbPaths.actionKey(v, Seat.SOUTH), RoomMapper.bidAction(julie, Seat.SOUTH, v, BidAction.Pass, now))
        assertEquals("Ce siège n'est pas le vôtre", store.rejections.getValue("SOUTH").reason)

        // Farid rejoue une intention sur un état périmé
        submit(DbPaths.actionKey(v - 1, Seat.SOUTH), RoomMapper.bidAction(farid, Seat.SOUTH, v - 1, BidAction.Pass, now))
        assertEquals("La partie a avancé entre-temps", store.rejections.getValue("SOUTH").reason)
        assertEquals(v, public.stateVersion)

        // Farid joue une carte… pendant les enchères (refus du moteur)
        val card = CardCodec.decode(store.hands.getValue("SOUTH").cards.first())
        submit(DbPaths.actionKey(v, Seat.SOUTH), RoomMapper.playAction(farid, Seat.SOUTH, v, card, now))
        assertEquals("Pas en phase de jeu", store.rejections.getValue("SOUTH").reason)
        assertEquals(v, public.stateVersion)
        assertTrue(store.actions.isEmpty(), "Toute intention est consommée, acceptée ou non")

        // Un coup légal efface le refus et fait avancer la partie
        submit(DbPaths.actionKey(v, Seat.SOUTH), RoomMapper.bidAction(farid, Seat.SOUTH, v, BidAction.Pass, now))
        assertTrue(public.stateVersion > v)
        assertFalse(store.rejections.containsKey("SOUTH"))
    }

    @Test
    fun `partie complete - 2 humains et 2 bots jusqu'a la victoire`() {
        start()
        var moves = 0
        while (store.meta?.status == RoomStatus.PLAYING.name && moves < 5_000) {
            val seat = humanToPlay() ?: error("L'arbitre attend sans qu'aucun humain ne doive jouer (${public.phase})")
            playAsClient(seat)
            moves++
        }
        assertEquals(RoomStatus.FINISHED.name, store.meta?.status)
        assertEquals("GAME_OVER", public.phase)
        assertNotNull(public.gameWinner)
        assertTrue(public.history.isNotEmpty())
        assertTrue(public.scores.ns >= 500 || public.scores.ew >= 500)
        // Farid et Julie (partenaires) : mise de 1, puis 2 jetons chacun en cas de victoire.
        val expected = if (public.gameWinner == "NORTH_SOUTH") 1001 else 999
        assertEquals(mapOf("uidA" to expected, "uidB" to expected), store.tokens.toMap())
    }

    @Test
    fun `deconnexion - un bot prend la place, le joueur la reprend a son retour`() {
        start()
        val v = public.stateVersion
        assertEquals(Seat.SOUTH, humanToPlay())

        store.presence["uidA"] = PresenceDto(online = false, lastChanged = now)
        referee.onPresenceChanged(code, "uidA")

        val south = store.seats.getValue("SOUTH")
        assertTrue(south.botControlled)
        assertEquals("uidA", south.uid, "La place reste réservée à Farid")
        assertTrue(public.stateVersion > v, "Le bot a joué pour Sud")
        assertEquals("SOUTH", public.bidding?.bids?.first()?.seat, "La première enchère (celle de Sud) a été faite par le bot")

        store.presence["uidA"] = PresenceDto(online = true, lastChanged = now)
        referee.onPresenceChanged(code, "uidA")
        assertFalse(store.seats.getValue("SOUTH").botControlled)
    }

    @Test
    fun `micro-coupure - pas de bot si le joueur revient pendant le delai de grace`() {
        start()
        val v = public.stateVersion
        store.presence["uidA"] = PresenceDto(online = false, lastChanged = now)
        // Pendant l'attente de grâce, le joueur se reconnecte.
        val flaky = Referee(
            store, RefereeCore(Random(7), BotLevel.EXPERT, timing), timing,
            clock = { now },
            sleeper = { ms ->
                now += ms
                store.presence["uidA"] = PresenceDto(online = true, lastChanged = now)
            },
        )
        flaky.onPresenceChanged(code, "uidA")
        assertFalse(store.seats.getValue("SOUTH").botControlled)
        assertEquals(v, public.stateVersion)
    }

    @Test
    fun `joueur inactif - le balayage joue pour lui apres le delai`() {
        start()
        val v = public.stateVersion
        referee.sweep()
        assertEquals(v, public.stateVersion, "Avant le délai : on attend le joueur")

        now += timing.turnTimeoutMs + 1
        referee.sweep()
        assertTrue(public.stateVersion > v, "Après le délai : l'arbitre a joué pour Sud")
        assertFalse(store.seats.getValue("SOUTH").botControlled, "Il reste maître de sa place")
    }
}
