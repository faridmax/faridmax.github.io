package com.coinche.app.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.ui.theme.CardBack
import com.coinche.app.ui.theme.CardBackDark
import com.coinche.app.ui.theme.CardBlack
import com.coinche.app.ui.theme.CardFace
import com.coinche.app.ui.theme.CardRed
import com.coinche.app.ui.theme.Gold
import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit

object CardSize {
    val Hand = 110.dp
    val Trick = 80.dp
    val Mini = 30.dp
    val Back = 40.dp

    /** Hauteur / largeur, calé sur les images des faces (272 × 382 px) pour ne pas les déformer. */
    const val RATIO = 1.404f
}

/**
 * Face d'une carte :
 * - taille normale : image de la carte (res/drawable-nodpi, voir [faceDrawable]) ;
 * - [compact] (dernier pli, ~30 dp) : index et symbole dessinés en Compose, plus lisibles que l'image réduite.
 * [shiny] : carte d'atout — liseré doré, halo et reflet lumineux qui balaie la carte.
 */
@Composable
fun PlayingCard(
    card: Card,
    modifier: Modifier = Modifier,
    width: Dp = CardSize.Hand,
    dimmed: Boolean = false,
    highlighted: Boolean = false,
    shiny: Boolean = false,
    compact: Boolean = width < 44.dp,
) {
    val color = if (card.suit.isRed) CardRed else CardBlack
    val height = width * CardSize.RATIO
    val shape = RoundedCornerShape(width * 0.08f)
    val border = when {
        highlighted -> BorderStroke(2.5.dp, Gold)
        shiny -> BorderStroke(2.dp, Gold.copy(alpha = 0.95f))
        else -> BorderStroke(0.6.dp, Color(0xFFB8B8B8))
    }
    Surface(
        modifier = modifier
            .size(width, height)
            .then(if (shiny) Modifier.shadow(10.dp, shape, ambientColor = Gold, spotColor = Gold) else Modifier),
        shape = shape,
        color = CardFace,
        shadowElevation = if (shiny) 0.dp else if (highlighted) 10.dp else 4.dp,
        border = border,
    ) {
        Box(Modifier.fillMaxSize()) {
            if (compact) {
                CornerIndex(card, color, width, Modifier.align(Alignment.TopStart).padding(start = 2.dp, top = 1.dp))
                Text(
                    card.suit.symbol, color = color, fontSize = (width.value * 0.5f).sp,
                    modifier = Modifier.align(Alignment.Center).offset(y = width * 0.12f),
                )
            } else {
                Image(
                    painter = painterResource(card.faceDrawable),
                    contentDescription = "${card.rank.frenchName} de ${card.suit.frenchName}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                )
            }
            if (shiny) ShineOverlay()
            if (dimmed) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
        }
    }
}

@Composable
private fun CornerIndex(card: Card, color: Color, width: Dp, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val rankSize = (width.value * 0.27f).sp
        Text(
            card.rank.label, color = color, fontWeight = FontWeight.Bold, fontSize = rankSize,
            lineHeight = rankSize, fontFamily = FontFamily.Serif,
            letterSpacing = if (card.rank == Rank.TEN) (-1.5).sp else 0.sp,
        )
        val suitSize = (width.value * 0.24f).sp
        Text(card.suit.symbol, color = color, fontSize = suitSize, lineHeight = suitSize)
    }
}

/** Reflet de l'atout : une bande lumineuse traverse la carte en diagonale, en boucle. */
@Composable
private fun ShineOverlay() {
    val transition = rememberInfiniteTransition(label = "shine")
    val pos by transition.animateFloat(
        initialValue = -0.7f, targetValue = 1.7f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1400, delayMillis = 1100, easing = LinearEasing)),
        label = "shinePos",
    )
    Box(
        Modifier.fillMaxSize().drawBehind {
            // Léger voile doré permanent + bande blanche mobile.
            drawRect(Gold.copy(alpha = 0.08f))
            val x = size.width * pos
            drawRect(
                Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.7f), Gold.copy(alpha = 0.3f), Color.Transparent),
                    start = Offset(x - size.width * 0.45f, 0f),
                    end = Offset(x + size.width * 0.45f, size.height),
                ),
            )
        },
    )
}

/** Dos de carte : bordeaux, cadre blanc et treillis doré. */
@Composable
fun CardBackView(modifier: Modifier = Modifier, width: Dp = CardSize.Back) {
    Surface(
        modifier = modifier.size(width, width * CardSize.RATIO),
        shape = RoundedCornerShape(width * 0.09f),
        color = Color.White,
        shadowElevation = 3.dp,
    ) {
        Canvas(Modifier.fillMaxSize().padding(width * 0.07f)) {
            drawRect(CardBack)
            val step = 7.dp.toPx()
            val line = Gold.copy(alpha = 0.35f)
            var x = -size.height
            while (x < size.width) {
                drawLine(line, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 1.dp.toPx())
                drawLine(line, Offset(x + size.height, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                x += step
            }
            val cx = size.width / 2
            val cy = size.height / 2
            val r = size.width * 0.28f
            val diamond = Path().apply {
                moveTo(cx, cy - r); lineTo(cx + r * 0.7f, cy); lineTo(cx, cy + r); lineTo(cx - r * 0.7f, cy); close()
            }
            drawPath(diamond, CardBackDark)
            drawPath(diamond, Gold, style = Stroke(width = 1.5.dp.toPx()))
        }
    }
}

@Preview
@Composable
private fun CardPreview() {
    PlayingCard(Card(Suit.HEARTS, Rank.KING), shiny = true)
}
