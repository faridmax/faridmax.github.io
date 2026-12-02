package com.coinche.domain.multiplayer

import kotlinx.coroutines.flow.Flow
import kotlin.random.Random

/** Fiche publique d'un joueur ([avatar] : numéro de portrait, dessiné par l'appli). */
data class PlayerProfile(
    val id: PlayerId,
    val name: String,
    val avatar: Int = 0,
    val stars: Int = 1,
    /** Code à donner à ses amis pour qu'ils envoient une demande. */
    val friendCode: String = "",
)

/** Invitation d'un ami à rejoindre son salon. */
data class GameInvite(val from: PlayerId, val name: String, val code: RoomCode, val sentAt: Long)

/**
 * Profil en ligne, jetons et amis. Une amitié demande l'accord des deux joueurs : on envoie une demande
 * avec le code ami, l'autre l'accepte. Seuls les amis peuvent inviter. Les jetons sont en lecture seule :
 * l'arbitre serveur débite les mises et verse les gains.
 */
interface SocialRepository {
    /** Connexion anonyme, création (une fois) du porte-jetons et du code ami, mise à jour de la fiche publique. */
    suspend fun publishProfile(name: String, avatar: Int, stars: Int): Result<PlayerProfile>
    suspend fun profile(id: PlayerId): PlayerProfile?

    /** Solde de jetons ; null tant qu'il est inconnu (hors ligne, pas encore créé). */
    fun observeTokens(): Flow<Int?>
    fun observeFriends(): Flow<List<PlayerProfile>>
    fun observeRequests(): Flow<List<PlayerProfile>>
    fun observeInvites(): Flow<List<GameInvite>>

    suspend fun requestFriend(friendCode: String): Result<Unit>
    suspend fun acceptFriend(id: PlayerId): Result<Unit>
    suspend fun declineFriend(id: PlayerId): Result<Unit>
    suspend fun removeFriend(id: PlayerId): Result<Unit>

    /** Invite un ami dans un salon dont on est membre. */
    suspend fun invite(friend: PlayerId, code: RoomCode, myName: String): Result<Unit>
    suspend fun dismissInvite(from: PlayerId): Result<Unit>
}

object FriendCode {
    const val LENGTH = 8
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    private val PATTERN = Regex("^[A-Z0-9]{$LENGTH}$")

    fun parse(input: String): String? =
        input.filterNot { it.isWhitespace() || it == '-' }.uppercase().takeIf { PATTERN.matches(it) }

    fun random(random: Random = Random.Default): String =
        String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })
}
