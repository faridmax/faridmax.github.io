package com.coinche.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coinche.app.presentation.shortLabel
import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Team
import com.coinche.domain.model.TeamScores
import kotlinx.coroutines.delay

/**
 * Bilan d'une donne. La donne suivante démarre toute seule après [AUTO_NEXT_SECONDS] secondes
 * (compte à rebours affiché) ; en fin de partie, annonce le vainqueur et propose une nouvelle partie.
 */
@Composable
fun RoundResultDialog(
    result: RoundResult,
    totalScores: TeamScores,
    gameWinner: Team?,
    onNextRound: () -> Unit,
    onNewGame: () -> Unit,
    onQuit: () -> Unit,
    seatName: (Seat) -> String = { it.label },
) {
    val title = when {
        gameWinner == Team.NORTH_SOUTH -> "Victoire !"
        gameWinner == Team.EAST_WEST -> "Défaite…"
        result.contractMade -> "Contrat réussi"
        else -> "Dedans !"
    }
    var remaining by remember(result) { mutableIntStateOf(AUTO_NEXT_SECONDS) }
    if (gameWinner == null) {
        LaunchedEffect(result) {
            while (remaining > 0) {
                delay(1_000)
                remaining--
            }
            onNextRound()
        }
    }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val c = result.contract
                Text(
                    "${c.shortLabel} par ${seatName(c.taker)} : " + if (result.contractMade) "réussi" else "chuté",
                    style = MaterialTheme.typography.bodyMedium,
                )
                result.capotTeam?.let { Text("Capot pour ${if (it == Team.NORTH_SOUTH) "nous" else "eux"} !", fontWeight = FontWeight.Bold) }
                ResultRow("", "Nous", "Eux", bold = true)
                HorizontalDivider()
                ResultRow("Plis", result.tricksWon)
                ResultRow("Points de cartes", result.cardPoints)
                ResultRow("Annonces", result.announcementPoints)
                ResultRow("Belote", result.belotePoints)
                HorizontalDivider()
                ResultRow("Marqués", result.awardedPoints, bold = true)
                ResultRow("Total", totalScores, bold = true)
            }
        },
        dismissButton = {
            if (gameWinner != null) OutlinedButton(onClick = onQuit) { Text("Quitter") }
        },
        confirmButton = {
            if (gameWinner != null) {
                Button(onClick = onNewGame) { Text("Nouvelle partie") }
            } else {
                Text(
                    "Donne suivante dans $remaining s…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

private const val AUTO_NEXT_SECONDS = 3

@Composable
private fun ResultRow(label: String, values: TeamScores, bold: Boolean = false) =
    ResultRow(label, values.northSouth.toString(), values.eastWest.toString(), bold)

@Composable
private fun ResultRow(label: String, us: String, them: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, Modifier.weight(2f), fontWeight = weight)
        Text(us, Modifier.weight(1f), fontWeight = weight, textAlign = TextAlign.End)
        Text(them, Modifier.weight(1f), fontWeight = weight, textAlign = TextAlign.End)
    }
}
