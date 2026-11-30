package com.coinche.domain.multiplayer

import com.coinche.domain.model.BidAction
import com.coinche.domain.model.Card
import com.coinche.domain.model.Seat
import com.coinche.domain.rules.GameRules
import kotlinx.coroutines.flow.Flow

/**
 * Port du mode multijoueur en ligne (Clean Architecture) : le domaine définit le contrat,
 * le module `:network` l'implémente avec Firebase (Anonymous Auth + Realtime Database).
 *
 * Principes :
 * - le client n'envoie que des **intentions** (prendre un siège, enchérir, jouer) ; l'arbitre serveur les valide
 *   avec le même `GameReducer` puis publie le nouvel état ;
 * - toutes les commandes sont `suspend` et renvoient un [Result] dont l'échec porte une [MultiplayerError] ;
 *   un succès signifie « intention acceptée par la base », pas « coup déjà joué » : la confirmation arrive
 *   par [observeRoomState] ;
 * - les actions de jeu sont rattachées à la `stateVersion` observée : une action sur un état périmé est refusée.
 */
interface MultiplayerRepository {

    /** Connexion anonyme (idempotente) : identifiant stable pour cette installation. */
    suspend fun signIn(): Result<PlayerId>

    /** Joueur connecté, ou null avant [signIn]. */
    val currentPlayer: PlayerId?

    /** Salon dans lequel ce joueur était assis (pour « Reprendre la partie en ligne »), s'il existe encore. */
    suspend fun lastRoom(): RoomCode?

    // ---------------------------------------------------------------- Salon

    /** Crée un salon privé avec un code unique à 6 caractères ; le créateur en devient l'hôte et membre. */
    suspend fun createRoom(playerName: String, rules: GameRules = GameRules()): Result<RoomCode>

    /** Rejoint un salon en attente ([MultiplayerError.RoomNotFound], [MultiplayerError.GameAlreadyStarted]). */
    suspend fun joinRoom(code: RoomCode, playerName: String): Result<Room>

    /**
     * Prend une place libre (Sud, Ouest, Nord, Est) : Nord-Sud contre Est-Ouest.
     * `seat = null` libère sa place. Changer de place = libérer puis prendre, de façon atomique.
     */
    suspend fun selectSeat(code: RoomCode, seat: Seat?): Result<Unit>

    /** Lance la partie (hôte seulement). Les places vides sont tenues par des bots si [fillWithBots]. */
    suspend fun startGame(code: RoomCode, fillWithBots: Boolean = true): Result<Unit>

    /** Quitte le salon. En pleine partie, un bot prend la place jusqu'au retour éventuel du joueur. */
    suspend fun leaveRoom(code: RoomCode): Result<Unit>

    // ---------------------------------------------------------------- Partie

    /** Enchère du joueur ([MultiplayerError.NotYourTurn] si ce n'est pas à lui de parler). */
    suspend fun placeBid(code: RoomCode, action: BidAction): Result<Unit>

    /** Carte jouée (validée par l'arbitre : obligation de fournir, couper, monter…). */
    suspend fun playCard(code: RoomCode, card: Card): Result<Unit>

    /** Déclare ses annonces au premier pli, avant de poser sa carte. */
    suspend fun declareAnnouncements(code: RoomCode): Result<Unit>

    // ---------------------------------------------------------------- Temps réel

    /**
     * État du salon en temps réel (`callbackFlow` sur la base) : lobby, partie en cours (vue masquée du joueur),
     * fin de partie ou fermeture. Le flux gère la présence (en ligne / hors ligne) tant qu'il est collecté.
     */
    fun observeRoomState(code: RoomCode): Flow<RoomState>

    // ---------------------------------------------------------------- Messages vocaux

    /** Envoie un message vocal (≤ 3 s) à la table ; refusé si le précédent date de moins de 3 s. */
    suspend fun sendVoice(code: RoomCode, audio: ByteArray): Result<Unit>

    /** Messages vocaux des AUTRES membres du salon, au fil de l'eau (les anciens ne sont pas rejoués). */
    fun observeVoice(code: RoomCode): Flow<VoiceMessage>
}
