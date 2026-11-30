package com.coinche.app.presentation.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coinche.app.presentation.common.ScreenScaffold
import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit
import com.coinche.domain.model.TrumpMode
import com.coinche.domain.rules.CardValues

/** Aide-mémoire. Le barème est lu directement dans CardValues : il ne peut pas diverger du moteur. */
@Composable
fun RulesScreen(onBack: () -> Unit) {
    ScreenScaffold(title = "Règles du jeu", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Title("But du jeu")
            Body("Deux équipes de deux (vous et Nord contre Est et Ouest). Chaque donne, une équipe s'engage sur un contrat ; la première équipe à atteindre le score de la partie gagne.")

            Title("Enchères")
            Body("De 80 à 180 par paliers de 10, puis Capot (tous les plis, 250) et Générale (tous les plis par le preneur seul, 500). Couleurs : ♥ ♦ ♠ ♣, Sans Atout, Tout Atout.")
            Body("Coincher double les points du contrat adverse, surcoincher les quadruple. Trois passes après une enchère la terminent ; quatre passes d'emblée : on redistribue.")

            Title("Jeu de la carte")
            Body("Il faut fournir la couleur demandée. Sinon, il faut couper (sauf si votre partenaire est maître) en montant sur l'atout déjà posé si possible. À l'atout, il faut toujours monter si on le peut.")

            Title("Valeur des cartes")
            PointsTable()
            Body("Le dernier pli rapporte 10 points (dix de der) : 162 points au total dans chaque mode.")

            Title("Annonces")
            Body("Carré de Valets : 200 · Carré de 9 : 150 · Carré de Rois, Dames, As ou 10 : 100 (pas de carré de 7 ni de 8).")
            Body("Suite de 5 cartes (Cent) : 100 · Suite de 4 (Cinquante) : 50 · Suite de 3 (Tierce) : 20 — cartes qui se suivent dans une même couleur, dans l'ordre 7, 8, 9, 10, Valet, Dame, Roi, As.")
            Body("On annonce au premier pli, avant de poser sa carte (bouton « Annoncer ») ; une annonce oubliée est perdue. À la fin du premier pli on compare : seule l'équipe qui a la meilleure annonce marque toutes les siennes (à égalité : la plus longue, puis la plus haute, puis l'atout). Les annonces comptent pour réaliser le contrat.")
            Body("Belote-Rebelote (Roi + Dame d'atout) : 20 points imprenables, annoncée automatiquement quand on joue ces cartes.")

            Title("Marque")
            Body("Le contrat est réussi si l'équipe preneuse fait au moins 82 points de plis (hors annonces, dix de der compris, sur 162) et au moins sa valeur (cartes + annonces + Belote). Sinon elle est « dedans » et la défense marque 160 + le contrat.")
        }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun PointsTable() {
    val modes = listOf(
        "Atout" to TrumpMode.Trump(Suit.HEARTS) to Suit.HEARTS,
        "Hors atout" to TrumpMode.Trump(Suit.HEARTS) to Suit.SPADES,
        "TA" to TrumpMode.AllTrump to Suit.SPADES,
        "SA" to TrumpMode.NoTrump to Suit.SPADES,
    )
    val ranks = listOf(Rank.JACK, Rank.NINE, Rank.ACE, Rank.TEN, Rank.KING, Rank.QUEEN, Rank.EIGHT, Rank.SEVEN)
    Column(Modifier.fillMaxWidth()) {
        Row {
            Text("", Modifier.weight(1.4f))
            modes.forEach { (labelMode, _) ->
                Text(labelMode.first, Modifier.weight(1f), fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            }
        }
        ranks.forEach { rank ->
            Row {
                Text(rank.frenchName, Modifier.weight(1.4f))
                modes.forEach { (labelMode, suit) ->
                    val points = CardValues.points(Card(suit, rank), labelMode.second)
                    Text("$points", Modifier.weight(1f), textAlign = TextAlign.End)
                }
            }
        }
    }
}
