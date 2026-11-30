package com.coinche.domain.rules

import kotlinx.serialization.Serializable

/** Mode de comptage des points d'une donne. */
enum class ScoringMode {
    /**
     * « Points faits + contrat » (défaut) :
     * - réussi, non coinché : preneurs = points faits + annonces + contrat ; défense = ses points faits + annonces ;
     * - réussi, coinché     : preneurs = 160 + contrat × multiplicateur + toutes les annonces ; défense = 0 ;
     * - chuté               : défense  = 160 + contrat × multiplicateur + toutes les annonces ; preneurs = 0.
     */
    POINTS_PLUS_CONTRACT,

    /**
     * « On ne marque que ce qu'on annonce » :
     * - réussi : preneurs = contrat × multiplicateur + leurs annonces ;
     * - chuté  : défense  = contrat × multiplicateur + toutes les annonces.
     */
    ANNOUNCED_ONLY,
}

/**
 * Variantes de règles, toutes réglables depuis l'écran Paramètres.
 * La Belote-Rebelote (20 points) est toujours ajoutée à l'équipe qui la détient.
 */
@Serializable
data class GameRules(
    val targetScore: Int = 2000,
    val scoringMode: ScoringMode = ScoringMode.POINTS_PLUS_CONTRACT,
    /** Tierces, cinquantes, cents et carrés (la Belote est toujours active). */
    val announcementsEnabled: Boolean = true,
    /** Déclarer automatiquement les annonces du joueur (sinon : bouton « Annoncer » au premier pli). */
    val autoDeclareAnnouncements: Boolean = false,
    /** En Tout Atout, chaque Roi + Dame de même couleur vaut une Belote. En Sans Atout il n'y a jamais de Belote. */
    val beloteInAllTrump: Boolean = true,
    /** Après une coinche, peut-on encore surenchérir (ce qui annule la coinche) ? */
    val allowOverbidAfterCoinche: Boolean = false,
    /** Si le partenaire est maître du pli, le joueur n'est obligé ni de couper ni de monter. */
    val partnerMasterFreesPlayer: Boolean = true,
)
