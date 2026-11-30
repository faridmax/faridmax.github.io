package com.coinche.app.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.coinche.app.presentation.game.HandCardUi
import com.coinche.domain.model.Card

/**
 * Main du joueur, en éventail au bas de l'écran ; le bas des cartes sort volontairement de l'écran.
 * - Distribution : seules les [visibleCount] premières cartes sont affichées ; chaque carte reçue
 *   « se pose » dans la main et l'éventail s'élargit au fil de la donne.
 * - Les cartes jouables montent et sont surlignées ; les autres sont assombries.
 * - Les atouts brillent (reflet doré animé).
 */
@Composable
fun HandView(
    cards: List<HandCardUi>,
    isMyTurnToPlay: Boolean,
    onCardClick: (Card) -> Unit,
    modifier: Modifier = Modifier,
    visibleCount: Int = cards.size,
    maxWidth: Dp = 620.dp,
) {
    val cardWidth = CardSize.Hand
    val shown = cards.take(visibleCount)
    BoxWithConstraints(modifier.width(maxWidth).height(126.dp)) {
        val count = shown.size
        val step = if (count <= 1) 0.dp else ((this.maxWidth - cardWidth) / (count - 1)).coerceAtMost(cardWidth * 0.62f)
        val totalWidth = cardWidth + step * (count - 1).coerceAtLeast(0)
        val startX = (this.maxWidth - totalWidth) / 2
        val center = (count - 1) / 2f

        shown.forEachIndexed { index, ui ->
            key(ui.card) {
                val appear = remember { Animatable(0f) }
                LaunchedEffect(Unit) { appear.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing)) }
                val x by animateDpAsState(startX + step * index, label = "handX")
                val playable = isMyTurnToPlay && ui.playable
                val lift by animateDpAsState(if (playable) 0.dp else 10.dp, label = "handLift")
                val arc = 1.2.dp * ((index - center) * (index - center))
                val angle = (index - center) * 2.5f

                PlayingCard(
                    card = ui.card,
                    width = cardWidth,
                    dimmed = isMyTurnToPlay && !ui.playable,
                    highlighted = playable,
                    shiny = ui.isTrump,
                    // La carte dépasse en bas de la zone (et de l'écran) : on la mesure sans la
                    // contraindre en hauteur, sinon elle serait écrasée et l'image déformée.
                    modifier = Modifier
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                        .offset {
                            val p = appear.value
                            IntOffset(x.roundToPx(), (8.dp + lift + arc + 60.dp * (1f - p)).roundToPx())
                        }
                        .graphicsLayer {
                            alpha = appear.value
                            rotationZ = angle
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .clickable(
                            enabled = playable,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onCardClick(ui.card) },
                )
            }
        }
    }
}
