package com.coinche.app.presentation.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.ui.theme.Gold
import com.coinche.app.ui.theme.Ink
import com.coinche.app.ui.theme.PanelBg
import com.coinche.domain.model.Announcement

/**
 * Proposition d'annonce au premier pli : les cartes concernées, le nom et la valeur de l'annonce,
 * et le bouton « Annoncer ». Si le joueur pose sa carte sans annoncer, l'annonce est perdue.
 */
@Composable
fun AnnouncementOffer(
    announcements: List<Announcement>,
    onDeclare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulse = rememberInfiniteTransition(label = "offer")
    val glow by pulse.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "offerGlow",
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = PanelBg,
        contentColor = Color.White,
        border = BorderStroke(2.dp, Gold.copy(alpha = glow)),
        shadowElevation = 10.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-16).dp)) {
                announcements.flatMap { it.cards }.distinct().forEach { card ->
                    PlayingCard(card, width = 38.dp, compact = true)
                }
            }
            Column {
                Text("Vous avez une annonce !", fontSize = 11.sp, color = Gold)
                Text(
                    announcements.joinToString(" + ") { it.displayLabel },
                    fontWeight = FontWeight.Bold, fontSize = 15.sp,
                )
                Text("${announcements.sumOf { it.points }} points", fontSize = 12.sp, color = Color(0xFFCFE6E2))
            }
            Button(
                onClick = onDeclare,
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
                modifier = Modifier.height(40.dp).graphicsLayer { scaleX = 0.97f + glow * 0.03f; scaleY = scaleX },
            ) { Text("Annoncer", fontWeight = FontWeight.Bold) }
        }
    }
}
