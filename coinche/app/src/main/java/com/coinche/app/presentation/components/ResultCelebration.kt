package com.coinche.app.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.ui.theme.Gold
import com.coinche.domain.model.RoundResult
import com.coinche.domain.model.Team
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Issue d'une donne, vue depuis l'équipe du joueur. */
enum class RoundOutcome { WIN, LOSE, CAPOT_WIN, CAPOT_LOSE, GAME_WIN, GAME_LOSE }

fun outcomeOf(result: RoundResult, gameWinner: Team?, us: Team = Team.NORTH_SOUTH): RoundOutcome = when {
    gameWinner != null -> if (gameWinner == us) RoundOutcome.GAME_WIN else RoundOutcome.GAME_LOSE
    result.capotTeam == us -> RoundOutcome.CAPOT_WIN
    result.capotTeam != null -> RoundOutcome.CAPOT_LOSE
    (result.contract.takerTeam == us) == result.contractMade -> RoundOutcome.WIN
    else -> RoundOutcome.LOSE
}

private val RoundOutcome.isWin get() = this == RoundOutcome.WIN || this == RoundOutcome.CAPOT_WIN || this == RoundOutcome.GAME_WIN

private fun titleOf(outcome: RoundOutcome, result: RoundResult, us: Team): String {
    val weTook = result.contract.takerTeam == us
    return when (outcome) {
        RoundOutcome.WIN -> if (weTook) "Contrat réussi !" else "Ils sont dedans !"
        RoundOutcome.LOSE -> if (weTook) "Dedans !" else "Contrat adverse réussi"
        RoundOutcome.CAPOT_WIN -> "CAPOT !"
        RoundOutcome.CAPOT_LOSE -> "Capot subi…"
        RoundOutcome.GAME_WIN -> "VICTOIRE !"
        RoundOutcome.GAME_LOSE -> "Défaite…"
    }
}

private class Particle(
    val x: Float, val delay: Float, val speed: Float, val size: Float,
    val color: Color, val spin: Float, val phase: Float, val round: Boolean,
)

/**
 * Animation plein écran de fin de donne (≈ 3 s, un toucher la passe), avant le bilan :
 * - gagné : confettis colorés et titre qui rebondit ;
 * - capot gagné / partie gagnée : pluie de confettis dorés, rayons de lumière tournants, titre géant ;
 * - perdu / capot subi / partie perdue : voile sombre, titre qui tremble, gouttes grises qui tombent.
 */
@Composable
fun ResultCelebration(
    result: RoundResult,
    gameWinner: Team?,
    onFinished: () -> Unit,
    us: Team = Team.NORTH_SOUTH,
) {
    val outcome = remember(result, gameWinner) { outcomeOf(result, gameWinner, us) }
    val big = outcome == RoundOutcome.CAPOT_WIN || outcome == RoundOutcome.GAME_WIN
    val duration = if (big) 3_600 else if (outcome.isWin) 2_800 else 2_400

    val particles = remember(outcome) {
        val rnd = Random(result.hashCode())
        val palette = when {
            big -> listOf(Gold, Color(0xFFFFE082), Color(0xFFFFF8E1), Color(0xFFFFB300))
            outcome.isWin -> listOf(Gold, Color(0xFFE53935), Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFFFFFFFF), Color(0xFFAB47BC))
            else -> listOf(Color(0x99B0BEC5), Color(0x9978909C), Color(0x99CFD8DC))
        }
        val count = if (big) 140 else if (outcome.isWin) 90 else 45
        List(count) {
            Particle(
                x = rnd.nextFloat(),
                delay = rnd.nextFloat() * 0.45f,
                speed = 0.7f + rnd.nextFloat() * 0.6f,
                size = if (outcome.isWin) 6f + rnd.nextFloat() * 8f else 3f + rnd.nextFloat() * 4f,
                color = palette[rnd.nextInt(palette.size)],
                spin = (rnd.nextFloat() - 0.5f) * 6f,
                phase = rnd.nextFloat() * 6.28f,
                round = !outcome.isWin || rnd.nextBoolean(),
            )
        }
    }

    val time = remember { Animatable(0f) }
    val scale = remember { Animatable(0.2f) }
    val shake = remember { Animatable(0f) }
    val dim = remember { Animatable(0f) }
    val finished = remember { mutableListOf(false) }
    fun finish() {
        if (!finished[0]) {
            finished[0] = true
            onFinished()
        }
    }

    LaunchedEffect(outcome) {
        coroutineScope {
            async { dim.animateTo(if (outcome.isWin) 0.35f else 0.55f, tween(350)) }
            async {
                scale.animateTo(
                    1f,
                    if (outcome.isWin) spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessLow)
                    else tween(450),
                )
            }
            if (!outcome.isWin) {
                async {
                    kotlinx.coroutines.delay(450)
                    repeat(4) {
                        shake.animateTo(14f, tween(55))
                        shake.animateTo(-14f, tween(55))
                    }
                    shake.animateTo(0f, tween(55))
                }
            }
            time.animateTo(1f, tween(duration, easing = LinearEasing))
        }
        finish()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = dim.value))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() },
        contentAlignment = Alignment.Center,
    ) {
        // Rayons de lumière tournants derrière le titre (capot / victoire)
        if (big) {
            Canvas(Modifier.fillMaxSize()) {
                val c = center
                val radius = size.maxDimension * 0.7f
                rotate(time.value * 120f, c) {
                    for (i in 0 until 16) {
                        val a = (i * 2 * PI / 16).toFloat()
                        drawLine(
                            Brush.radialGradient(listOf(Gold.copy(alpha = 0.55f), Color.Transparent), c, radius),
                            c, Offset(c.x + cos(a) * radius, c.y + sin(a) * radius),
                            strokeWidth = 46.dp.toPx(),
                        )
                    }
                }
            }
        }

        // Confettis (gagné) ou gouttes (perdu)
        Canvas(Modifier.fillMaxSize()) {
            val t = time.value
            particles.forEach { p ->
                val local = ((t - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
                if (local <= 0f) return@forEach
                val y = -30.dp.toPx() + local * p.speed * (size.height + 80.dp.toPx())
                val x = p.x * size.width + sin(local * 7f + p.phase) * (if (outcome.isWin) 28.dp.toPx() else 4.dp.toPx())
                val s = p.size.dp.toPx()
                val alpha = if (local > 0.85f) (1f - local) / 0.15f else 1f
                if (p.round) {
                    drawCircle(p.color.copy(alpha = p.color.alpha * alpha), radius = s / 2, center = Offset(x, y))
                } else {
                    rotate(local * p.spin * 360f, Offset(x, y)) {
                        drawRect(p.color.copy(alpha = alpha), topLeft = Offset(x - s / 2, y - s / 4), size = Size(s, s / 2))
                    }
                }
            }
        }

        // Titre + détail des points
        Column(
            Modifier
                .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (big) Text("★ ★ ★", color = Gold, fontSize = 26.sp)
            if (!outcome.isWin) Text("💔", fontSize = 44.sp)
            Text(
                titleOf(outcome, result, us),
                style = TextStyle(
                    color = when {
                        big -> Gold
                        outcome.isWin -> Color.White
                        else -> Color(0xFFFFCDD2)
                    },
                    fontSize = if (big) 64.sp else 46.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    textAlign = TextAlign.Center,
                    shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 6f), 12f),
                ),
            )
            val detail = buildString {
                if (outcome == RoundOutcome.CAPOT_WIN) append("Les 8 plis pour nous · ")
                if (outcome == RoundOutcome.CAPOT_LOSE) append("Les 8 plis pour eux · ")
                append("Nous +${result.awardedPoints[us]}   ·   Eux +${result.awardedPoints[us.opponent]}")
            }
            Text(
                detail,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
            Text("Toucher pour continuer", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
}
