package com.coinche.domain.ai

import kotlin.random.Random

/** Prénoms des bots, arabes ou français, tirés au sort à chaque partie. */
object BotNames {
    private val women = listOf(
        "Yasmine", "Leïla", "Amina", "Salma", "Nour", "Samira", "Inès", "Khadija", "Malika", "Rania", "Zineb", "Houda",
        "Camille", "Juliette", "Claire", "Margaux", "Élodie", "Sophie", "Manon", "Hélène", "Chloé", "Aurélie", "Léa", "Brigitte",
    )
    private val men = listOf(
        "Karim", "Youssef", "Mehdi", "Omar", "Rachid", "Samir", "Bilal", "Hassan", "Nabil", "Tarek", "Ismaël", "Walid",
        "Antoine", "Julien", "Marcel", "Lucas", "Étienne", "Olivier", "Gaston", "Mathieu", "Pierre", "Nicolas", "Hugo", "Bernard",
    )

    fun isWoman(name: String): Boolean = name in women
    fun isKnown(name: String): Boolean = name in women || name in men

    /** [count] prénoms différents, jamais celui d'un joueur déjà à la table ([taken]). */
    fun pick(count: Int, taken: Collection<String> = emptyList(), random: Random = Random.Default): List<String> =
        (women + men).filter { name -> taken.none { it.equals(name, ignoreCase = true) } }.shuffled(random).take(count)
}
