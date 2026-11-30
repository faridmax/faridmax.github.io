package com.coinche.app.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.coinche.app.ui.theme.MatFill
import com.coinche.app.ui.theme.MatLine
import com.coinche.domain.model.PlayedCard
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Suit
import kotlinx.coroutines.delay

val MatWidth = 360.dp
val MatHeight = 224.dp

/** Place de chaque carte sur le tapis : légèrement décalée vers le joueur, les cartes se chevauchent. */
private fun slotOffset(seat: Seat): DpOffset = when (seat) {
    Seat.SOUTH -> DpOffset(4.dp, 34.dp)
    Seat.NORTH -> DpOffset((-4).dp, (-34).dp)
    Seat.WEST -> DpOffset((-58).dp, 2.dp)
    Seat.EAST -> DpOffset(58.dp, (-2).dp)
}

/** Point de départ / d'arrivée hors du tapis, du côté du joueur. */
private fun farOffset(seat: Seat): DpOffset = when (seat) {
    Seat.SOUTH -> DpOffset(0.dp, 260.dp)
    Seat.NORTH -> DpOffset(0.dp, (-260).dp)
    Seat.WEST -> DpOffset((-460).dp, 0.dp)
    Seat.EAST -> DpOffset(460.dp, 0.dp)
}

private fun tilt(seat: Seat): Float = when (seat) {
    Seat.SOUTH -> 3f
    Seat.EAST -> 12f
    Seat.NORTH -> -4f
    Seat.WEST -> -12f
}

/**
 * Tapis central et pli en cours.
 * - Jeu : chaque carte glisse depuis le joueur qui la pose jusqu'à sa place.
 * - Ramassage : la carte gagnante est surlignée, puis tout le pli file vers le gagnant.
 */
@Composable
fun TrickArea(
    plays: List<PlayedCard>,
    winner: Seat?,
    modifier: Modifier = Modifier,
    /** Couleur d'atout : ses cartes brillent aussi sur le tapis. */
    trumpSuit: Suit? = null,
    /** Durée pendant laquelle le moteur laisse le pli complet affiché (EngineTiming.trickDisplayMs). */
    trickDisplayMs: Long = 1_200,
) {
    val collect = remember { Animatable(0f) }
    LaunchedEffect(winner) {
        if (winner == null) {
            collect.snapTo(0f)
        } else {
            delay(trickDisplayMs * 45 / 100)
            collect.animateTo(1f, tween(durationMillis = (trickDisplayMs * 40 / 100).toInt(), easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier
            .size(MatWidth, MatHeight)
            .background(MatFill, RoundedCornerShape(14.dp))
            .border(2.dp, MatLine, RoundedCornerShape(14.dp))
            .padding(4.dp)
            .border(1.dp, MatLine.copy(alpha = 0.25f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center,
    ) {
        MatCorner("♣", Alignment.TopStart)
        MatCorner("♦", Alignment.TopEnd)
        MatCorner("♥", Alignment.BottomStart)
        MatCorner("♠", Alignment.BottomEnd)

        plays.forEach { play ->
            key(play.card) {
                val enter = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    enter.animateTo(1f, tween(durationMillis = 300, easing = FastOutSlowInEasing))
                }
                val slot = slotOffset(play.seat)
                val from = farOffset(play.seat)
                val to = winner?.let(::farOffset) ?: slot

                PlayingCard(
                    card = play.card,
                    width = CardSize.Trick,
                    highlighted = winner == play.seat,
                    shiny = play.card.suit == trumpSuit,
                    modifier = Modifier
                        .offset {
                            val placed = lerp(from, slot, enter.value)
                            val pos = lerp(placed, to, collect.value)
                            IntOffset(pos.x.roundToPx(), pos.y.roundToPx())
                        }
                        .graphicsLayer {
                            alpha = 1f - collect.value * 0.9f
                            rotationZ = tilt(play.seat)
                        },
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.MatCorner(symbol: String, alignment: Alignment) {
    Text(
        symbol,
        color = Color.White.copy(alpha = 0.22f),
        fontSize = 18.sp,
        modifier = Modifier.align(alignment).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}
