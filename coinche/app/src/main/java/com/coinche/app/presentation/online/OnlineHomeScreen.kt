package com.coinche.app.presentation.online

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.coinche.app.presentation.components.TargetScoreDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.ui.theme.GlassScreenBrush
import com.coinche.app.ui.theme.GlassAccent
import com.coinche.app.ui.theme.Ink
import com.coinche.app.ui.theme.GlassPanel
import com.coinche.app.ui.theme.GlassBorder

/** Accueil en ligne : deux cartes côte à côte (paysage) — créer un salon / rejoindre avec un code. */
@Composable
fun OnlineHomeScreen(
    state: OnlineScreenState.Home,
    onCreate: (targetScore: Int) -> Unit,
    onJoin: (String) -> Unit,
    onResume: () -> Unit,
    onBack: () -> Unit,
) {
    var choosingTarget by rememberSaveable { mutableStateOf(false) }
    if (choosingTarget) {
        TargetScoreDialog(
            onChoose = { choosingTarget = false; onCreate(it) },
            onDismiss = { choosingTarget = false },
        )
    }
    var codeInput by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(GlassScreenBrush).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) { Text("← Menu", color = Color.White) }
            Text(
                "Jouer en ligne", modifier = Modifier.align(Alignment.Center),
                color = GlassAccent, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
            )
        }
        Text(
            "Nord-Sud contre Est-Ouest · invitez 1 à 3 amis, les places libres sont tenues par des bots",
            color = Color(0xFFCFE6E2), fontSize = 13.sp,
        )

        Row(
            Modifier.fillMaxWidth().weight(1f).padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeCard("Créer une partie", "Un code à partager avec vos amis. Mise : 1 jeton par partie.") {
                Button(
                    onClick = { choosingTarget = true }, enabled = !state.busy,
                    colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Ink),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) { Text("Créer un salon", fontWeight = FontWeight.Bold) }
            }
            HomeCard("Rejoindre une partie", "Saisissez le code reçu (ex. COIN42).") {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().filter(Char::isLetterOrDigit).take(6) },
                    singleLine = true,
                    placeholder = { Text("CODE") },
                    textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp, textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onJoin(codeInput) }),
                    modifier = Modifier.fillMaxWidth(),
                )
                val canJoin = !state.busy && codeInput.length == 6
                val joinColor = if (canJoin) GlassAccent else Color.White.copy(alpha = 0.35f)
                OutlinedButton(
                    onClick = { onJoin(codeInput) }, enabled = canJoin,
                    border = BorderStroke(1.5.dp, joinColor),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) { Text("Rejoindre", color = joinColor, fontWeight = FontWeight.Bold) }
            }
        }

        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
            when {
                state.busy -> CircularProgressIndicator(color = GlassAccent, modifier = Modifier.size(28.dp))
                state.lastRoom != null -> TextButton(onClick = onResume) {
                    Text("↻ Revenir au salon ${state.lastRoom.value}", color = GlassAccent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun HomeCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.width(330.dp),
        shape = RoundedCornerShape(18.dp),
        color = GlassPanel,
        border = BorderStroke(1.dp, GlassBorder),
        contentColor = Color.White,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = GlassAccent, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 13.sp, color = Color(0xFFCFE6E2))
            content()
        }
    }
}
