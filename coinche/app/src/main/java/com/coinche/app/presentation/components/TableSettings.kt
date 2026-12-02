package com.coinche.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coinche.app.presentation.settings.SettingsViewModel
import com.coinche.app.ui.theme.GlassText
import com.coinche.app.ui.theme.glassFrame
import com.coinche.app.ui.theme.glassPane
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

/** Côté du bouton : les autres commandes du coin (micro en ligne) se calent dessus. */
val TableSettingsSize = 48.dp

/** Le menu se replie seul après ce délai sans appui : il couvre le joueur de droite. */
private const val AUTO_CLOSE_MS = 5_000L

private val OffColor = Color(0xFFFF6B6B)

/** Bouton « Réglages » de la table : déroule vers le haut musique, sons et vibreur, collés en colonne. */
@Composable
fun TableSettings(modifier: Modifier = Modifier, viewModel: SettingsViewModel = koinViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(open, settings) {
        if (open) {
            delay(AUTO_CLOSE_MS)
            open = false
        }
    }
    val shape = RoundedCornerShape(12.dp)
    val pane = RoundedCornerShape(8.dp)
    Column(modifier.width(TableSettingsSize), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
        ) {
            Column(Modifier.clip(shape).glassFrame(shape).padding(4.dp).clip(pane).glassPane(pane)) {
                ToggleCell("Musique", settings.musicEnabled, { v -> viewModel.update { it.copy(musicEnabled = v) } }) { drawNote(it) }
                Separator()
                ToggleCell("Sons", settings.soundEnabled, { v -> viewModel.update { it.copy(soundEnabled = v) } }) { drawSpeaker(it) }
                Separator()
                ToggleCell("Vibreur", settings.hapticsEnabled, { v -> viewModel.update { it.copy(hapticsEnabled = v) } }) { drawVibration(it) }
            }
        }
        Surface(
            onClick = { open = !open }, modifier = Modifier.size(TableSettingsSize), shape = shape,
            color = Color.Transparent, contentColor = GlassText, shadowElevation = 8.dp,
        ) {
            Box(Modifier.glassFrame(shape).padding(4.dp).glassPane(pane), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Settings, contentDescription = "Réglages du son", modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun Separator() = Box(Modifier.fillMaxWidth().height(1.dp).background(GlassText.copy(alpha = 0.35f)))

/** Icône claire quand c'est actif ; estompée et barrée de rouge quand c'est coupé. */
@Composable
private fun ToggleCell(label: String, on: Boolean, onChange: (Boolean) -> Unit, draw: DrawScope.(Color) -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(46.dp)
            .toggleable(on, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(26.dp)) {
            draw(if (on) GlassText else GlassText.copy(alpha = 0.5f))
            if (!on) {
                val w = size.width
                drawLine(OffColor, Offset(w * 0.08f, w * 0.08f), Offset(w * 0.92f, w * 0.92f), w * 0.11f, StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawNote(color: Color) {
    val w = size.width
    val beam = Path().apply {
        moveTo(w * 0.34f, w * 0.16f)
        lineTo(w * 0.86f, w * 0.06f)
        lineTo(w * 0.86f, w * 0.24f)
        lineTo(w * 0.34f, w * 0.34f)
        close()
    }
    drawPath(beam, color)
    drawRect(color, Offset(w * 0.34f, w * 0.3f), Size(w * 0.08f, w * 0.5f))
    drawRect(color, Offset(w * 0.78f, w * 0.2f), Size(w * 0.08f, w * 0.5f))
    drawOval(color, Offset(w * 0.12f, w * 0.7f), Size(w * 0.3f, w * 0.23f))
    drawOval(color, Offset(w * 0.56f, w * 0.6f), Size(w * 0.3f, w * 0.23f))
}

private fun DrawScope.drawSpeaker(color: Color) {
    val w = size.width
    val horn = Path().apply {
        moveTo(w * 0.06f, w * 0.36f)
        lineTo(w * 0.24f, w * 0.36f)
        lineTo(w * 0.5f, w * 0.14f)
        lineTo(w * 0.5f, w * 0.86f)
        lineTo(w * 0.24f, w * 0.64f)
        lineTo(w * 0.06f, w * 0.64f)
        close()
    }
    drawPath(horn, color)
    listOf(0.17f, 0.36f).forEach { r ->
        drawArc(
            color, -50f, 100f, false, Offset(w * (0.52f - r), w * (0.5f - r)), Size(w * r * 2, w * r * 2),
            style = Stroke(w * 0.08f, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawVibration(color: Color) {
    val w = size.width
    drawRoundRect(color, Offset(w * 0.32f, w * 0.1f), Size(w * 0.36f, w * 0.8f), CornerRadius(w * 0.07f), style = Stroke(w * 0.09f))
    drawCircle(color, w * 0.045f, Offset(w * 0.5f, w * 0.76f))
    listOf(0.18f to 0.3f, 0.04f to 0.4f).forEach { (x, top) ->
        listOf(x, 1f - x).forEach {
            drawLine(color, Offset(w * it, w * top), Offset(w * it, w * (1f - top)), w * 0.08f, StrokeCap.Round)
        }
    }
}
