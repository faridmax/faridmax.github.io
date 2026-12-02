package com.coinche.app.presentation.stats

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.coinche.app.presentation.components.AvatarImage
import com.coinche.app.presentation.components.Avatars
import com.coinche.app.presentation.menu.StarBadge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import com.coinche.app.ui.theme.Gold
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
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }

    ScreenScaffold(title = "Profil et statistiques", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(width = 120.dp, height = 88.dp)) {
                    AvatarImage(settings.avatar, Modifier.size(84.dp).border(3.dp, Gold, CircleShape).padding(2.dp))
                    StarBadge(s.stars, 60.dp, Modifier.align(Alignment.BottomEnd).offset(y = 4.dp))
                }
                Column {
                    Text(settings.playerName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(if (s.stars == 1) "1 étoile de mérite" else "${s.stars} étoiles de mérite", color = Gold)
                    Text("Prochaine étoile dans ${s.winsToNextStar} victoire(s)", style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("Votre portrait", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(Avatars.count) { id ->
                    val selected = id == settings.avatar
                    AvatarImage(
                        id,
                        Modifier.size(72.dp)
                            .border(if (selected) 4.dp else 1.dp, if (selected) Gold else Color.White.copy(alpha = 0.4f), CircleShape)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .clickable { viewModel.setAvatar(id) },
                    )
                }
            }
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
            text = { Text("Vos statistiques et vos étoiles gagnées seront effacées définitivement. Vos jetons sont conservés.") },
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
