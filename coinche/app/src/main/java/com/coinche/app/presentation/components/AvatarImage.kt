package com.coinche.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.coinche.domain.ai.BotNames
import com.coinche.domain.model.Seat

/** Portraits affichés à la table (place → numéro) ; une place absente garde son initiale. */
val LocalSeatAvatars = compositionLocalOf<Map<Seat, Int>> { emptyMap() }

private enum class Hair { CURLY_LONG, BOB, VEIL, PONYTAIL, SHORT, CAP, AFRO, SWEPT }

private class Look(
    val label: String,
    val woman: Boolean,
    val background: Color,
    val skin: Color,
    val hair: Hair,
    val hairColor: Color,
    val clothes: Color,
    val glasses: Boolean = false,
    val beard: Boolean = false,
    val earrings: Boolean = false,
)

/** Portraits originaux dessinés en code : 4 femmes puis 4 hommes. */
object Avatars {
    private val looks = listOf(
        Look("Femme, cheveux bouclés", true, Color(0xFFE88C6A), Color(0xFFB97850), Hair.CURLY_LONG, Color(0xFF2A1A18), Color(0xFFF6D264), earrings = true),
        Look("Femme, carré blond", true, Color(0xFF6E9BD8), Color(0xFFF6CDAE), Hair.BOB, Color(0xFFE5B552), Color(0xFF8C2232)),
        Look("Femme voilée", true, Color(0xFFF0C05A), Color(0xFFE0AA80), Hair.VEIL, Color(0xFF6A4C9C), Color(0xFF4A3372)),
        Look("Femme rousse à lunettes", true, Color(0xFF6FB58A), Color(0xFFF9D8C0), Hair.PONYTAIL, Color(0xFFB9492A), Color(0xFF2F4B7C), glasses = true),
        Look("Homme brun barbu", false, Color(0xFFD9A441), Color(0xFFD79C70), Hair.SHORT, Color(0xFF2B1D18), Color(0xFF355C4A), beard = true),
        Look("Homme à casquette", false, Color(0xFFB27CC8), Color(0xFFF2C4A2), Hair.CAP, Color(0xFF7A4B2A), Color(0xFFE9E4D8)),
        Look("Homme, coupe afro", false, Color(0xFF5AAFC0), Color(0xFF7C4B30), Hair.AFRO, Color(0xFF1E1412), Color(0xFFD9552F)),
        Look("Homme aux cheveux gris", false, Color(0xFFC0675C), Color(0xFFF0C6A8), Hair.SWEPT, Color(0xFFB9BCC2), Color(0xFF2B3440), glasses = true, beard = true),
    )
    val count get() = looks.size

    /** Portrait réservé aux bots. */
    const val ROBOT = 100

    fun label(id: Int) = if (id == ROBOT) "Robot" else looks[Math.floorMod(id, count)].label

    /** Portraits des bots hors ligne, accordés à leur prénom et différents de [mine]. */
    fun forBots(names: Map<Seat, String>, mine: Int): Map<Seat, Int> {
        val free = looks.indices.filter { it != mine }.toMutableList()
        return names.mapValues { (_, name) ->
            val id = free.firstOrNull { !BotNames.isKnown(name) || looks[it].woman == BotNames.isWoman(name) } ?: free.first()
            free -= id
            id
        }
    }

    fun draw(scope: DrawScope, id: Int) {
        val s = scope.size.minDimension / 100f
        scope.scale(s, s, Offset.Zero) {
            if (id == ROBOT) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF6D7F95), Color(0xFF39475A)), endY = 100f), size = Size(100f, 100f))
                robotHead(Offset(50f, 52f), 1.15f, Color(0xFFE8B84A))
            } else {
                portrait(looks[Math.floorMod(id, count)])
            }
        }
    }

    private fun DrawScope.portrait(l: Look) {
        drawRect(Brush.radialGradient(listOf(l.background.lighten(0.35f), l.background), Offset(50f, 35f), 70f), size = Size(100f, 100f))
        hairBack(l)
        // Buste et cou
        val bust = Path().apply {
            moveTo(10f, 102f); cubicTo(12f, 82f, 30f, 78f, 42f, 75f); lineTo(58f, 75f); cubicTo(70f, 78f, 88f, 82f, 90f, 102f); close()
        }
        drawPath(bust, l.clothes)
        drawRoundRect(l.skin.darken(0.12f), Offset(42f, 60f), Size(16f, 20f), CornerRadius(7f))
        drawOval(l.skin.darken(0.06f), Offset(41f, 72f), Size(18f, 10f))
        // Oreilles et visage
        if (l.hair != Hair.VEIL) {
            drawCircle(l.skin.darken(0.08f), 4.5f, Offset(28.5f, 48f))
            drawCircle(l.skin.darken(0.08f), 4.5f, Offset(71.5f, 48f))
        }
        val face = Path().apply {
            moveTo(29f, 42f); cubicTo(29f, 18f, 71f, 18f, 71f, 42f)
            cubicTo(71f, 58f, 62f, 70f, 50f, 70f); cubicTo(38f, 70f, 29f, 58f, 29f, 42f); close()
        }
        drawPath(face, l.skin)
        if (l.beard) {
            val beard = Path().apply {
                moveTo(29f, 46f); cubicTo(33f, 54f, 38f, 55f, 43f, 54f); quadraticTo(50f, 51f, 57f, 54f)
                cubicTo(62f, 55f, 67f, 54f, 71f, 46f); cubicTo(72f, 64f, 62f, 75f, 50f, 75f); cubicTo(38f, 75f, 28f, 64f, 29f, 46f); close()
            }
            drawPath(beard, l.hairColor)
        }
        // Joues, yeux, sourcils, nez, bouche
        if (!l.beard) {
            drawCircle(Color(0xFFE0604F).copy(alpha = 0.22f), 5f, Offset(36f, 53f))
            drawCircle(Color(0xFFE0604F).copy(alpha = 0.22f), 5f, Offset(64f, 53f))
        }
        val ink = Color(0xFF2A1E1C)
        val brow = if (l.hair == Hair.VEIL) Color(0xFF3A2620) else l.hairColor.darken(0.25f)
        for (x in listOf(41f, 59f)) {
            drawOval(Color.White, Offset(x - 4.6f, 41.5f), Size(9.2f, 7.6f))
            drawCircle(ink, 2.9f, Offset(x, 45.4f))
            drawCircle(Color.White, 0.95f, Offset(x + 1f, 44.3f))
            val lid = Path().apply { moveTo(x - 5f, 44f); quadraticTo(x, 39.2f, x + 5f, 44f) }
            drawPath(lid, ink, style = Stroke(if (l.woman) 1.7f else 1f, cap = StrokeCap.Round))
            val arch = Path().apply { moveTo(x - 5.5f, 38.6f); quadraticTo(x, 34.4f, x + 5.5f, 38.2f) }
            drawPath(arch, brow, style = Stroke(if (l.woman) 1.5f else 2.5f, cap = StrokeCap.Round))
        }
        val nose = Path().apply { moveTo(50.5f, 46f); quadraticTo(53.5f, 53f, 49f, 53.5f) }
        drawPath(nose, l.skin.darken(0.25f), style = Stroke(1.4f, cap = StrokeCap.Round))
        val smile = Path().apply { moveTo(42.5f, 58.5f); quadraticTo(50f, 61f, 57.5f, 58.5f); quadraticTo(50f, 68f, 42.5f, 58.5f); close() }
        drawPath(smile, Color.White)
        drawPath(smile, if (l.woman) Color(0xFFB83244) else Color(0xFF7B3A32), style = Stroke(if (l.woman) 1.8f else 1.2f))
        hairFront(l)
        if (l.glasses) {
            val frame = Color(0xFF30303A)
            drawCircle(Color.White.copy(alpha = 0.18f), 7.6f, Offset(41f, 45.5f))
            drawCircle(Color.White.copy(alpha = 0.18f), 7.6f, Offset(59f, 45.5f))
            drawCircle(frame, 7.6f, Offset(41f, 45.5f), style = Stroke(1.6f))
            drawCircle(frame, 7.6f, Offset(59f, 45.5f), style = Stroke(1.6f))
            drawLine(frame, Offset(48.6f, 45f), Offset(51.4f, 45f), 1.6f)
            drawLine(frame, Offset(33.4f, 44f), Offset(29f, 43f), 1.6f)
            drawLine(frame, Offset(66.6f, 44f), Offset(71f, 43f), 1.6f)
        }
        if (l.earrings) for (x in listOf(27.5f, 72.5f)) drawCircle(Color(0xFFFFE08A), 3.4f, Offset(x, 56f), style = Stroke(1.6f))
    }

    private fun DrawScope.hairBack(l: Look) {
        val c = l.hairColor
        when (l.hair) {
            Hair.CURLY_LONG -> listOf(
                26f to 30f, 22f to 42f, 20f to 54f, 22f to 66f, 27f to 75f, 74f to 30f, 78f to 42f, 80f to 54f, 78f to 66f, 73f to 75f, 50f to 22f,
            ).forEach { (x, y) -> drawCircle(c, 11f, Offset(x, y)) }
            Hair.BOB -> drawRoundRect(c, Offset(21f, 16f), Size(58f, 52f), CornerRadius(26f, 22f))
            Hair.PONYTAIL -> {
                val tail = Path().apply { moveTo(66f, 20f); cubicTo(96f, 16f, 92f, 52f, 84f, 74f); cubicTo(80f, 60f, 76f, 46f, 64f, 34f); close() }
                drawPath(tail, c)
            }
            Hair.AFRO -> drawCircle(c, 31f, Offset(50f, 34f))
            Hair.VEIL -> {
                val veil = Path().apply {
                    moveTo(22f, 46f); cubicTo(20f, 4f, 80f, 4f, 78f, 46f); cubicTo(78f, 66f, 86f, 80f, 84f, 94f); lineTo(16f, 94f)
                    cubicTo(14f, 80f, 22f, 66f, 22f, 46f); close()
                }
                drawPath(veil, c)
            }
            else -> Unit
        }
    }

    private fun DrawScope.hairFront(l: Look) {
        val c = l.hairColor
        when (l.hair) {
            Hair.CURLY_LONG -> listOf(31f to 30f, 37f to 23f, 45f to 19f, 54f to 19f, 62f to 23f, 69f to 30f)
                .forEach { (x, y) -> drawCircle(c, 7.5f, Offset(x, y)) }
            Hair.BOB -> {
                val fringe = Path().apply {
                    moveTo(26f, 46f); cubicTo(24f, 12f, 76f, 12f, 74f, 46f); cubicTo(70f, 38f, 66f, 32f, 60f, 28f)
                    cubicTo(52f, 36f, 38f, 36f, 32f, 36f); cubicTo(30f, 40f, 28f, 43f, 26f, 46f); close()
                }
                drawPath(fringe, c)
                drawPath(Path().apply { moveTo(40f, 22f); quadraticTo(52f, 18f, 62f, 25f) }, c.lighten(0.35f), style = Stroke(1.6f, cap = StrokeCap.Round))
            }
            Hair.VEIL -> {
                // Bord du voile autour du visage, puis drapé sous le menton.
                val edge = Path().apply {
                    moveTo(30f, 60f); cubicTo(24f, 44f, 28f, 22f, 50f, 21f); cubicTo(72f, 22f, 76f, 44f, 70f, 60f)
                    cubicTo(64f, 70f, 58f, 72f, 50f, 72f); cubicTo(42f, 72f, 36f, 70f, 30f, 60f); close()
                }
                drawPath(edge, c, style = Stroke(5.5f))
                val drape = Path().apply { moveTo(24f, 62f); cubicTo(38f, 82f, 62f, 82f, 76f, 62f); lineTo(80f, 92f); lineTo(20f, 92f); close() }
                drawPath(drape, c)
                drawPath(Path().apply { moveTo(26f, 70f); cubicTo(40f, 88f, 62f, 86f, 76f, 70f) }, c.lighten(0.25f), style = Stroke(1.6f))
            }
            Hair.PONYTAIL -> drawPath(
                Path().apply {
                    moveTo(27f, 44f); cubicTo(22f, 10f, 78f, 10f, 73f, 44f); cubicTo(70f, 34f, 64f, 29f, 56f, 27f)
                    cubicTo(44f, 28f, 32f, 32f, 27f, 44f); close()
                },
                c,
            )
            Hair.SHORT -> drawPath(
                Path().apply {
                    moveTo(28f, 43f); cubicTo(22f, 14f, 40f, 12f, 52f, 13f); cubicTo(70f, 13f, 78f, 22f, 72f, 43f)
                    cubicTo(70f, 34f, 68f, 30f, 62f, 29f); lineTo(38f, 29f); cubicTo(32f, 31f, 30f, 36f, 28f, 43f); close()
                },
                c,
            )
            Hair.SWEPT -> drawPath(
                Path().apply {
                    moveTo(27f, 45f); cubicTo(24f, 26f, 32f, 16f, 46f, 15f); cubicTo(62f, 8f, 80f, 20f, 73f, 45f)
                    cubicTo(71f, 36f, 68f, 31f, 62f, 27f); cubicTo(52f, 32f, 42f, 31f, 34f, 29f); cubicTo(31f, 34f, 29f, 39f, 27f, 45f); close()
                },
                c,
            )
            Hair.AFRO -> drawPath(
                Path().apply { moveTo(28f, 42f); cubicTo(28f, 14f, 72f, 14f, 72f, 42f); cubicTo(66f, 27f, 34f, 27f, 28f, 42f); close() },
                c,
            )
            Hair.CAP -> {
                drawRoundRect(c, Offset(27.5f, 32f), Size(4.5f, 14f), CornerRadius(2f))
                drawRoundRect(c, Offset(68f, 32f), Size(4.5f, 14f), CornerRadius(2f))
                val cap = Path().apply { moveTo(26f, 34f); cubicTo(24f, 6f, 76f, 6f, 74f, 34f); quadraticTo(50f, 26f, 26f, 34f); close() }
                drawPath(cap, Color(0xFF28588F))
                val visor = Path().apply { moveTo(25f, 34f); quadraticTo(50f, 21f, 75f, 34f); quadraticTo(50f, 33f, 25f, 34f); close() }
                drawPath(visor, Color(0xFF1B3F69))
                drawCircle(Color(0xFFF2C14E), 3.4f, Offset(50f, 19f))
            }
        }
    }

    /** Tête de robot (bots, cadres d'entraînement), centrée en [c]. */
    fun DrawScope.robotHead(c: Offset, k: Float, accent: Color) {
        val metal = Brush.verticalGradient(listOf(Color(0xFFF4F1E8), Color(0xFFB8BCC4)), startY = c.y - 24 * k, endY = c.y + 24 * k)
        drawLine(Color(0xFF8A8F99), Offset(c.x, c.y - 20 * k), Offset(c.x, c.y - 31 * k), 2.4f * k)
        drawCircle(accent, 4f * k, Offset(c.x, c.y - 32 * k))
        for (d in listOf(-1, 1)) drawRoundRect(accent, Offset(c.x + d * 26 * k - 3.5f * k, c.y - 7 * k), Size(7 * k, 15 * k), CornerRadius(3 * k))
        drawRoundRect(metal, Offset(c.x - 25 * k, c.y - 20 * k), Size(50 * k, 41 * k), CornerRadius(13 * k))
        drawRoundRect(Color(0xFF232A36), Offset(c.x - 19 * k, c.y - 12 * k), Size(38 * k, 25 * k), CornerRadius(9 * k))
        for (d in listOf(-1, 1)) {
            drawCircle(accent, 4.2f * k, Offset(c.x + d * 8.5f * k, c.y - 2 * k))
            drawCircle(Color.White, 1.4f * k, Offset(c.x + d * 8.5f * k + 1.2f * k, c.y - 3.4f * k))
        }
        val mouth = Path().apply { moveTo(c.x - 6 * k, c.y + 6 * k); quadraticTo(c.x, c.y + 11 * k, c.x + 6 * k, c.y + 6 * k) }
        drawPath(mouth, accent, style = Stroke(1.8f * k, cap = StrokeCap.Round))
    }
}

private fun Color.lighten(f: Float) = Color(red + (1 - red) * f, green + (1 - green) * f, blue + (1 - blue) * f, alpha)
private fun Color.darken(f: Float) = Color(red * (1 - f), green * (1 - f), blue * (1 - f), alpha)

/** Portrait rond d'un joueur. */
@Composable
fun AvatarImage(id: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1f).clip(CircleShape).semantics { contentDescription = Avatars.label(id) }) {
        Avatars.draw(this, id)
    }
}
