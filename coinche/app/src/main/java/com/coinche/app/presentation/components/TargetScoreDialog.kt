package com.coinche.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.ui.theme.GlassAccent
import com.coinche.app.ui.theme.Ink
import com.coinche.domain.settings.GameSettings

/** Choix du score à atteindre pour gagner, avant de lancer une partie (hors ligne ou en ligne). */
@Composable
fun TargetScoreDialog(onChoose: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Partie en combien de points ?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("La première équipe qui atteint ce score gagne la partie.")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GameSettings.TARGET_SCORES.forEach { target ->
                        Button(
                            onClick = { onChoose(target) },
                            colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Ink),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f).height(52.dp),
                        ) { Text("$target", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
