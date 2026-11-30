package com.coinche.app.presentation.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coinche.app.presentation.common.ScreenScaffold
import org.koin.androidx.compose.koinViewModel
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    onBack: () -> Unit,
    viewModel: StatsViewModel = koinViewModel(),
) {
    val s by viewModel.stats.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }

    ScreenScaffold(title = "Statistiques", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatCard(
                "Parties",
                "Jouées" to "${s.gamesPlayed}",
                "Gagnées" to "${s.gamesWon}",
                "Taux de victoire" to s.winRate.percent(),
            )
            StatCard(
                "Vos contrats",
                "Pris" to "${s.myContracts}",
                "Réussis" to "${s.myContractsMade}",
                "Réussite" to s.myContractRate.percent(),
            )
            StatCard(
                "Équipe",
                "Contrats pris" to "${s.teamContracts}",
                "Réussite" to s.teamContractRate.percent(),
                "Adversaires mis dedans" to "${s.opponentContractsSet}",
                "Coinches" to "${s.coinchesByTeam}",
                "Capots" to "${s.capotsByTeam}",
            )
            StatCard(
                "Donnes",
                "Jouées" to "${s.roundsPlayed}",
                "Points marqués" to "${s.totalPointsScored}",
                "Meilleure donne" to "${s.bestRoundScore}",
            )
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Réinitialiser les statistiques")
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Réinitialiser ?") },
            text = { Text("Toutes vos statistiques seront effacées définitivement.") },
            confirmButton = {
                TextButton(onClick = { viewModel.reset(); confirmReset = false }) { Text("Effacer") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun StatCard(title: String, vararg rows: Pair<String, String>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            rows.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(label, Modifier.weight(1f))
                    Text(value, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun Double.percent(): String = "${(this * 100).roundToInt()} %"
