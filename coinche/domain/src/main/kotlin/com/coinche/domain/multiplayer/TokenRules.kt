package com.coinche.domain.multiplayer

import com.coinche.domain.model.Seat
import com.coinche.domain.model.Team

/**
 * Jetons des parties en ligne (monnaie fictive, sans valeur réelle).
 * Chaque place mise [STAKE] : le pot vaut toujours 4 jetons, bots compris. L'équipe gagnante se le partage ;
 * un joueur dont le partenaire est un bot reçoit la totalité. Un joueur momentanément remplacé par un bot
 * (déconnexion) garde son siège, donc sa part. Si les gagnants sont deux bots, le pot est perdu.
 */
object TokenRules {
    const val INITIAL = 1_000
    const val STAKE = 1
    val POT = STAKE * Seat.entries.size

    /** Gain de chaque siège HUMAIN de l'équipe gagnante ; [humans] = sièges occupés par un vrai joueur. */
    fun payouts(humans: Set<Seat>, winner: Team, pot: Int = POT): Map<Seat, Int> {
        val winners = humans.filter { it.team == winner }
        return if (winners.isEmpty()) emptyMap() else winners.associateWith { pot / winners.size }
    }
}
