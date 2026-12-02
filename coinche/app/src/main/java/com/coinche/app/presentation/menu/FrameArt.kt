package com.coinche.app.presentation.menu

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.presentation.components.PlayingCard
import com.coinche.app.ui.theme.Ink
import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Cadres de l'accueil : des objets sobres, éclairés et ombrés, sur fond de verre. */
enum class FrameScene(val title: String) {
    CARDS("Classique"),
    HOURGLASS("Stratège"),
    CUP("Maître"),
    GLOBE("En ligne"),
}

@Composable
fun FrameSceneArt(scene: FrameScene, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (scene == FrameScene.CARDS) {
            // Les quatre Valets, maîtres à l'atout.
            listOf(Suit.CLUBS, Suit.DIAMONDS, Suit.SPADES, Suit.HEARTS).forEachIndexed { i, suit ->
                val t = i - 1.5f
                PlayingCard(
                    Card(suit, Rank.JACK), width = 50.dp,
                    modifier = Modifier
                        .offset(x = (t * 17).dp, y = (kotlin.math.abs(t) * 4).dp)
                        .graphicsLayer { rotationZ = t * 11f },
                )
            }
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val k = size.minDimension / 100f
                translate((size.width - 100 * k) / 2, (size.height - 100 * k) / 2) {
                    scale(k, k, Offset.Zero) {
                        when (scene) {
                            FrameScene.HOURGLASS -> hourglass()
                            FrameScene.CUP -> cup()
                            else -> globe()
                        }
                    }
                }
            }
        }
    }
}

/** Métal ou bois tourné : sombre sur les bords, reflet à gauche. */
private fun turned(dark: Color, mid: Color, light: Color, from: Float, to: Float) = Brush.horizontalGradient(
    0f to dark, 0.14f to mid, 0.3f to light, 0.46f to mid, 0.8f to dark, 1f to mid, startX = from, endX = to,
)

private fun gold(from: Float, to: Float) = turned(Color(0xFF6E4611), Color(0xFFC79230), Color(0xFFFFF0B5), from, to)
private fun wood(from: Float, to: Float) = turned(Color(0xFF2A130B), Color(0xFF6A3520), Color(0xFFA9694A), from, to)

private fun DrawScope.groundShadow(cx: Float, y: Float, half: Float) {
    drawOval(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), Offset(cx, y), half),
        Offset(cx - half, y - 5f), Size(half * 2, 10f),
    )
}

private fun DrawScope.hourglass() {
    groundShadow(50f, 94f, 36f)
    // Colonnes arrière
    for (x in listOf(27f, 70f)) drawRect(wood(x, x + 3f), Offset(x, 14f), Size(3f, 74f))
    val glass = Path().apply {
        moveTo(33f, 14f); cubicTo(31f, 36f, 47f, 42f, 48.4f, 50f); cubicTo(47f, 58f, 31f, 64f, 33f, 87f)
        lineTo(67f, 87f); cubicTo(69f, 64f, 53f, 58f, 51.6f, 50f); cubicTo(53f, 42f, 69f, 36f, 67f, 14f); close()
    }
    drawPath(glass, Brush.horizontalGradient(listOf(Color(0x99CFE9EE), Color(0x33FFFFFF), Color(0x2296B8C0), Color(0x88B6D6DC)), 32f, 68f))
    val sand = Brush.horizontalGradient(listOf(Color(0xFFB57F35), Color(0xFFF2CE86), Color(0xFFB98339)), 34f, 66f)
    drawPath(Path().apply { moveTo(35.2f, 29f); quadraticTo(50f, 32f, 64.8f, 29f); cubicTo(61f, 39f, 52.5f, 43f, 50.8f, 50f); lineTo(49.2f, 50f); cubicTo(47.5f, 43f, 39f, 39f, 35.2f, 29f); close() }, sand)
    drawLine(Color(0xFFE8BF74), Offset(50f, 49f), Offset(50f, 78f), 0.9f)
    drawPath(Path().apply { moveTo(34.2f, 86.5f); cubicTo(36f, 80f, 45f, 79f, 50f, 73f); cubicTo(55f, 79f, 64f, 80f, 65.8f, 86.5f); close() }, sand)
    drawPath(glass, Color(0xCCE6F7FA), style = Stroke(0.9f))
    // Reflets du verre
    for ((y0, y1) in listOf(19f to 33f, 70f to 82f)) {
        drawLine(Color.White.copy(alpha = 0.75f), Offset(37.5f, y0), Offset(38.5f, y1), 1.6f, StrokeCap.Round)
    }
    drawRoundRect(gold(47f, 53f), Offset(46.6f, 48.6f), Size(6.8f, 2.8f), CornerRadius(1.2f))
    // Colonnes avant, socles en bois et filets de laiton
    for (x in listOf(22f, 74f)) {
        drawRoundRect(wood(x, x + 4.5f), Offset(x, 13f), Size(4.5f, 76f), CornerRadius(2f))
        for (y in listOf(30f, 50f, 70f)) drawRoundRect(gold(x - 1, x + 5.5f), Offset(x - 1f, y), Size(6.5f, 2.6f), CornerRadius(1.2f))
    }
    for (y in listOf(6f, 86f)) {
        drawRoundRect(wood(15f, 85f), Offset(15f, y), Size(70f, 8.5f), CornerRadius(3f))
        drawRoundRect(gold(17f, 83f), Offset(17f, if (y < 50f) y + 8f else y - 1.4f), Size(66f, 2f), CornerRadius(1f))
        drawLine(Color.White.copy(alpha = 0.25f), Offset(19f, y + 1.4f), Offset(81f, y + 1.4f), 0.7f)
    }
}

private fun DrawScope.cup() {
    groundShadow(50f, 94f, 34f)
    // Anses
    for (d in listOf(-1f, 1f)) {
        val handle = Path().apply {
            moveTo(50f + d * 24f, 17f); cubicTo(50f + d * 46f, 12f, 50f + d * 42f, 42f, 50f + d * 15f, 46f)
        }
        drawPath(handle, Color(0xFF5E3B0E), style = Stroke(5.2f, cap = StrokeCap.Round))
        drawPath(handle, Brush.verticalGradient(listOf(Color(0xFFFFE9A6), Color(0xFFB57F26)), 12f, 46f), style = Stroke(3.4f, cap = StrokeCap.Round))
    }
    val bowl = Path().apply {
        moveTo(24f, 12f); cubicTo(24f, 42f, 36f, 55f, 46f, 59f); lineTo(54f, 59f); cubicTo(64f, 55f, 76f, 42f, 76f, 12f); close()
    }
    drawPath(bowl, gold(24f, 76f))
    drawPath(bowl, Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.3f)), 30f, 60f))
    // Ouverture
    drawOval(Color(0xFFD9A544), Offset(23f, 7.5f), Size(54f, 9.5f))
    drawOval(Brush.verticalGradient(listOf(Color(0xFF4A2D09), Color(0xFF9C6B1F)), 8f, 16f), Offset(25.5f, 8.9f), Size(49f, 6.6f))
    drawOval(Color(0xFFFFF0B5), Offset(23f, 7.5f), Size(54f, 9.5f), style = Stroke(0.8f))
    // Pique gravé et filet
    spade(Offset(50.4f, 33.8f), 1.1f, Color(0xFFFFEFB8))
    spade(Offset(50f, 33f), 1.1f, Color(0xFF5E3B0E))
    // Pied
    drawPath(Path().apply { moveTo(46f, 58f); cubicTo(48f, 66f, 47f, 70f, 40f, 76f); lineTo(60f, 76f); cubicTo(53f, 70f, 52f, 66f, 54f, 58f); close() }, gold(40f, 60f))
    drawRoundRect(gold(43f, 57f), Offset(43f, 60f), Size(14f, 3.6f), CornerRadius(1.8f))
    drawRoundRect(gold(36f, 64f), Offset(36f, 74.5f), Size(28f, 3.6f), CornerRadius(1.6f))
    // Socle en bois et plaque
    drawPath(Path().apply { moveTo(33f, 78f); lineTo(67f, 78f); lineTo(71f, 93f); lineTo(29f, 93f); close() }, wood(29f, 71f))
    drawRoundRect(gold(40f, 60f), Offset(40f, 82f), Size(20f, 6.4f), CornerRadius(1f))
    drawLine(Color(0xFF6E4611), Offset(43f, 85.2f), Offset(57f, 85.2f), 0.9f)
}

private fun DrawScope.globe() {
    groundShadow(50f, 94f, 32f)
    // Pied
    drawPath(Path().apply { moveTo(47f, 78f); lineTo(53f, 78f); cubicTo(53f, 85f, 60f, 87f, 68f, 89f); lineTo(32f, 89f); cubicTo(40f, 87f, 47f, 85f, 47f, 78f); close() }, gold(38f, 62f))
    drawRoundRect(wood(27f, 73f), Offset(27f, 88f), Size(46f, 5.6f), CornerRadius(2.4f))
    val c = Offset(50f, 43f)
    val r = 31f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF5FA7B5), Color(0xFF1F5D70), Color(0xFF0A2733)), Offset(39f, 30f), 46f), r, c)
    // Parallèles et méridiens en laiton
    val line = Color(0xFFE5C273).copy(alpha = 0.6f)
    for (w in listOf(0.36f, 0.76f)) drawOval(line, Offset(c.x - r * w, c.y - r), Size(2 * r * w, 2 * r), style = Stroke(0.6f))
    drawLine(line, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 0.6f)
    for (f in listOf(-0.6f, 0f, 0.6f)) {
        val half = r * kotlin.math.sqrt(1 - f * f)
        drawLine(line, Offset(c.x - half, c.y + r * f), Offset(c.x + half, c.y + r * f), 0.6f)
    }
    // Quatre joueurs reliés
    val nodes = listOf(Offset(50f, 21f), Offset(71f, 42f), Offset(50f, 64f), Offset(29f, 42f))
    nodes.forEachIndexed { i, a ->
        val b = nodes[(i + 1) % 4]
        val m = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
        val bend = Offset(m.x + (m.x - c.x) * 0.5f, m.y + (m.y - c.y) * 0.5f)
        drawPath(Path().apply { moveTo(a.x, a.y); quadraticTo(bend.x, bend.y, b.x, b.y) }, Color(0xFFFFE9AE), style = Stroke(1.2f, cap = StrokeCap.Round))
    }
    nodes.forEach {
        drawCircle(Color(0xFFFFE9AE).copy(alpha = 0.3f), 6f, it)
        drawCircle(Color(0xFF6E4611), 3.9f, it)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF6D6), Color(0xFFD9A544)), Offset(it.x - 1, it.y - 1), 4f), 3.2f, it)
    }
    drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), Offset(37f, 26f), 13f), Offset(24f, 16f), Size(26f, 20f))
    // Arc de laiton
    drawArc(Brush.verticalGradient(listOf(Color(0xFFFFF0B5), Color(0xFF9A6A1E)), 8f, 80f), -75f, 170f, false, Offset(c.x - r - 3.5f, c.y - r - 3.5f), Size(2 * r + 7f, 2 * r + 7f), style = Stroke(2.6f, cap = StrokeCap.Round))
    drawCircle(gold(47f, 53f), 3f, Offset(50f, 78f))
}

private fun DrawScope.spade(c: Offset, k: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y - 10 * k)
        cubicTo(c.x + 3 * k, c.y - 4 * k, c.x + 9 * k, c.y - 2 * k, c.x + 8 * k, c.y + 3 * k)
        cubicTo(c.x + 7 * k, c.y + 7 * k, c.x + 2 * k, c.y + 6 * k, c.x + k, c.y + 3 * k)
        lineTo(c.x + 3 * k, c.y + 10 * k)
        lineTo(c.x - 3 * k, c.y + 10 * k)
        lineTo(c.x - k, c.y + 3 * k)
        cubicTo(c.x - 2 * k, c.y + 6 * k, c.x - 7 * k, c.y + 7 * k, c.x - 8 * k, c.y + 3 * k)
        cubicTo(c.x - 9 * k, c.y - 2 * k, c.x - 3 * k, c.y - 4 * k, c.x, c.y - 10 * k)
        close()
    }
    drawPath(p, color)
}

/** Grande étoile dorée avec le nombre d'étoiles de mérite à l'intérieur. */
@Composable
fun StarBadge(stars: Int, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val c = Offset(center.x, center.y + this.size.height * 0.03f)
            val outer = this.size.minDimension * 0.46f
            val path = Path()
            repeat(10) { i ->
                val r = if (i % 2 == 0) outer else outer * 0.58f
                val a = -PI / 2 + i * PI / 5
                val x = c.x + r * cos(a).toFloat()
                val y = c.y + r * sin(a).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, Color(0xFF5E1520), style = Stroke(outer * 0.26f, join = StrokeJoin.Round))
            drawPath(path, Color.White, style = Stroke(outer * 0.13f, join = StrokeJoin.Round))
            drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFFE98F), Color(0xFFF2B32E))))
        }
        val text = "$stars"
        val fontSize = size.value * when (text.length) { 1 -> 0.42f; 2 -> 0.34f; else -> 0.25f }
        Text(
            text, color = Ink, fontWeight = FontWeight.Black, fontSize = fontSize.sp, lineHeight = fontSize.sp,
            modifier = Modifier.offset(y = size * 0.03f + 0.dp),
        )
    }
}
