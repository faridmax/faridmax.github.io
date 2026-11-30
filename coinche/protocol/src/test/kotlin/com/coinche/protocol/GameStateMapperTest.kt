package com.coinche.protocol

import com.coinche.domain.ai.BotLevel
import com.coinche.domain.ai.CoincheBot
import com.coinche.domain.engine.Dealer
import com.coinche.domain.engine.GameAction
import com.coinche.domain.engine.GameEvent
import com.coinche.domain.engine.GameReducer
import com.coinche.domain.engine.ReduceResult
import com.coinche.domain.engine.viewFor
import com.coinche.domain.model.Card
import com.coinche.domain.model.GamePhase
import com.coinche.domain.model.GameState
import com.coinche.domain.model.PlayerType
import com.coinche.domain.model.Seat
import com.coinche.domain.rules.GameRules
import com.coinche.protocol.dto.PublicStateDto
import com.coinche.protocol.mapper.CardCodec
import com.coinche.protocol.mapper.GameStateMapper
import com.coinche.protocol.mapper.RoomMapper
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Le protocole est vérifié sur des parties complètes jouées par l'IA (toutes les phases : enchères, coinches,
 * annonces déclarées ou oubliées, plis, capots, fins de donne et de partie).
 */
class GameStateMapperTest {

    /** Chaque état atteint + les événements produits pour y arriver. */
    private fun playGames(seed: Int, rounds: Int): List<Pair<GameState, List<GameEvent>>> {
        val random = Random(seed)
        val dealer = Dealer(random)
        val bot = CoincheBot(BotLevel.EXPERT, random)
        var state = GameState.initial(rules = GameRules(targetScore = 1000))
        val states = mutableListOf(state to emptyList<GameEvent>())
        fun step(action: GameAction) {
            val r = assertIs<ReduceResult.Success>(GameReducer.reduce(state, action), "Refusé : $action")
            state = r.state
            states += state to r.events
        }
        repeat(rounds) {
            if (state.phase is GamePhase.GameOver) state = GameState.initial(rules = state.rules)
            step(GameAction.StartRound(dealer.newDeck()))
            while (true) {
                val seat = state.currentSeat
                when (state.phase) {
                    GamePhase.Bidding -> step(GameAction.PlaceBid(seat, bot.chooseBid(state.viewFor(seat))))
                    GamePhase.Playing -> {
                        // Sud (humain) déclare ses annonces une fois sur deux : on couvre « déclarée » et « perdue ».
                        if (seat == Seat.SOUTH && state.pendingAnnouncements(seat).isNotEmpty() && random.nextBoolean()) {
                            step(GameAction.DeclareAnnouncements(seat))
                        }
                        step(GameAction.PlayCard(seat, bot.chooseCard(state.viewFor(seat))))
                    }
                    is GamePhase.TrickCompleted -> step(GameAction.CollectTrick)
                    else -> break
                }
            }
        }
        return states
    }

    private val games by lazy { playGames(seed = 2026, rounds = 40) }

    @Test
    fun `aller-retour arbitre - l'etat reconstitue est identique a chaque etape`() {
        games.forEachIndexed { version, (state, _) ->
            val public = GameStateMapper.toPublic(state, stateVersion = version.toLong())
            val back = GameStateMapper.fromServer(public, RoomMapper.seatsFor(state), GameStateMapper.toHands(state))
            assertEquals(state, back, "Divergence à l'étape $version (${state.phase})")
        }
    }

    @Test
    fun `evenements - publies puis relus a l'identique (cartes d'une annonce oubliee exceptees)`() {
        games.forEach { (state, events) ->
            val public = GameStateMapper.toPublic(state, stateVersion = 1, events = events)
            val expected = events.map {
                if (it is GameEvent.AnnouncementsForfeited) it.copy(announcements = emptyList()) else it
            }
            assertEquals(expected, GameStateMapper.eventsFrom(public))
        }
    }

    @Test
    fun `anti-triche - le noeud public ne contient aucune carte encore en main, sauf annonce declaree`() {
        var checked = 0
        games.forEach { (state, events) ->
            val public = GameStateMapper.toPublic(state, stateVersion = 1, events = events)
            val inHands = Seat.entries.flatMap { state.hand(it) }.map(CardCodec::encode).toSet()
            val shownOnPurpose = public.announcements.flatMap { it.cards }.toSet()
            val leaked = (cardsIn(public) intersect inHands) - shownOnPurpose
            assertTrue(leaked.isEmpty(), "Cartes en main exposées publiquement : $leaked (${state.phase})")
            checked++
        }
        assertTrue(checked > 500)
    }

    @Test
    fun `anti-triche - les mains privees ne contiennent que les cartes de leur siege`() {
        games.forEach { (state, _) ->
            GameStateMapper.toHands(state).forEach { (seatName, hand) ->
                val seat = Seat.valueOf(seatName)
                assertEquals(state.hand(seat).map(CardCodec::encode), hand.cards)
                assertTrue(hand.announcements.all { it.seat == seatName })
            }
        }
    }

    @Test
    fun `vue client masquee - meme jeu legal que l'etat reel, rien d'autre`() {
        games.forEach { (state, _) ->
            val public = GameStateMapper.toPublic(state, stateVersion = 1)
            val hands = GameStateMapper.toHands(state)
            for (me in Seat.entries) {
                val client = GameStateMapper.fromClient(public, RoomMapper.seatsFor(state), me, hands.getValue(me.name))
                // Ma main est réelle, celles des autres sont masquées mais de la bonne taille.
                assertEquals(state.hand(me), client.hand(me))
                for (other in Seat.entries - me) {
                    assertEquals(state.hand(other).size, client.hand(other).size)
                    assertTrue(client.hand(other).all { it == GameStateMapper.MASKED_CARD })
                    assertTrue(client.player(other).type != PlayerType.HUMAN)
                }
                assertEquals(me, client.humanSeat)
                // Ce que l'interface calcule pour moi est identique à l'état réel de l'arbitre.
                val real = state.viewFor(me)
                val masked = client.viewFor(me)
                assertEquals(real.legalCards, masked.legalCards)
                assertEquals(real.bidOptions, masked.bidOptions)
                assertEquals(state.pendingAnnouncements(me), client.pendingAnnouncements(me))
                // Aucune annonce secrète d'un autre siège ne fuit dans ma vue.
                assertTrue(client.announcements.all { it.seat == me || (it.declared && !it.type.isBelote) })
            }
        }
    }

    /** Toutes les cartes présentes dans le nœud public (plis, annonces, événements). */
    private fun cardsIn(p: PublicStateDto): Set<String> = buildSet {
        p.currentTrick?.plays?.forEach { add(it.card) }
        p.completedTricks.forEach { t -> t.plays.forEach { add(it.card) } }
        p.announcements.forEach { addAll(it.cards) }
        p.lastEvents.forEach { e ->
            e.card?.let(::add)
            e.announcements?.forEach { addAll(it.cards) }
        }
    }

    @Test
    fun `codec - les 32 cartes et les 6 modes`() {
        Card.FULL_DECK.forEach { assertEquals(it, CardCodec.decode(CardCodec.encode(it))) }
        assertEquals(32, Card.FULL_DECK.map(CardCodec::encode).toSet().size)
        assertEquals("TH", CardCodec.encode(Card(com.coinche.domain.model.Suit.HEARTS, com.coinche.domain.model.Rank.TEN)))
        com.coinche.domain.model.TrumpMode.ALL.forEach { assertEquals(it, CardCodec.decodeMode(CardCodec.encodeMode(it))) }
    }
}
