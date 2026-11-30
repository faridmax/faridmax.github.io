package com.coinche.app.presentation.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coinche.app.presentation.components.PlayingCard
import com.coinche.app.presentation.components.TargetScoreDialog
import com.coinche.app.ui.theme.FeltBrush
import com.coinche.app.ui.theme.Gold
import com.coinche.app.ui.theme.Ink
import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit

/** Menu en paysage : logo et éventail de Valets à gauche, boutons à droite. */
@Composable
fun MenuScreen(
    canResume: Boolean,
    onResume: () -> Unit,
    onNewGame: (targetScore: Int) -> Unit,
    onSettings: () -> Unit,
    onStats: () -> Unit,
    onRules: () -> Unit,
    onOnline: () -> Unit = {},
) {
    var choosingTarget by remember { mutableStateOf(false) }
    if (choosingTarget) {
        TargetScoreDialog(
            onChoose = { choosingTarget = false; onNewGame(it) },
            onDismiss = { choosingTarget = false },
        )
    }
    Row(
        Modifier.fillMaxSize().background(FeltBrush).safeDrawingPadding().padding(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.height(140.dp).width(260.dp), contentAlignment = Alignment.Center) {
                val suits = listOf(Suit.SPADES, Suit.HEARTS, Suit.CLUBS, Suit.DIAMONDS)
                suits.forEachIndexed { i, suit ->
                    val angle = (i - 1.5f) * 12f
                    PlayingCard(
                        Card(suit, Rank.JACK),
                        width = 76.dp,
                        modifier = Modifier
                            .offset(x = ((i - 1.5f) * 38).dp, y = (kotlin.math.abs(i - 1.5f) * 8).dp)
                            .graphicsLayer { rotationZ = angle },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Coinche", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif, color = Gold,
            )
            Text("Belote coinchée", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }

        Column(
            Modifier.width(300.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val buttonModifier = Modifier.fillMaxWidth().height(42.dp)
            val primary = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)
            if (canResume) {
                Button(onClick = onResume, modifier = buttonModifier, colors = primary) { Text("Reprendre la partie", fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = { choosingTarget = true }, modifier = buttonModifier) { Text("Nouvelle partie", color = Color.White) }
            } else {
                Button(onClick = { choosingTarget = true }, modifier = buttonModifier, colors = primary) { Text("Nouvelle partie", fontWeight = FontWeight.Bold) }
            }
            OutlinedButton(
                onClick = onOnline,
                modifier = buttonModifier,
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Gold),
            ) { Text("🌐  Jouer en ligne (4 joueurs)", color = Gold, fontWeight = FontWeight.Bold) }
            OutlinedButton(onClick = onSettings, modifier = buttonModifier) { Text("Réglages", color = Color.White) }
            OutlinedButton(onClick = onStats, modifier = buttonModifier) { Text("Statistiques", color = Color.White) }
            OutlinedButton(onClick = onRules, modifier = buttonModifier) { Text("Règles du jeu", color = Color.White) }
        }
    }
}
