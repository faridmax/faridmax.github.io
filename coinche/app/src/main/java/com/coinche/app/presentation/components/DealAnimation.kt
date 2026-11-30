package com.coinche.app.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.coinche.domain.model.Seat
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Chorégraphie de la distribution, identique à la règle du moteur (Dealer.deal) :
 * paquets de 3, 2 puis 3 cartes, en commençant par le joueur qui suit le donneur,
 * puis dans le sens du jeu (Sud → Ouest → Nord → Est).
 *
 * La progression va de 0 à [TOTAL] : la carte i décolle à i et arrive à i + [FLIGHT].
 */
object DealSequence {
    const val CARDS = 32
    const val FLIGHT = 3f
    const val TOTAL = CARDS + FLIGHT
    private val PACKETS = listOf(3, 2, 3)

    fun order(dealer: Seat): List<Seat> =
        PACKETS.flatMap { packet -> (1..4).flatMap { offset -> List(packet) { dealer.next(offset) } } }

    /** Nombre de cartes déjà arrivées chez [seat] à l'instant [progress]. */
    fun dealtCount(order: List<Seat>, seat: Seat, progress: Float): Int {
        val arrived = (floor(progress - FLIGHT).toInt() + 1).coerceIn(0, CARDS)
        return order.take(arrived).count { it == seat }
    }
}

/** Point d'arrivée des cartes de chaque joueur, relatif au centre de l'écran. */
private fun seatTarget(seat: Seat, halfW: androidx.compose.ui.unit.Dp, halfH: androidx.compose.ui.unit.Dp): DpOffset = when (seat) {
    Seat.SOUTH -> DpOffset(0.dp, halfH - 50.dp)
    Seat.NORTH -> DpOffset(0.dp, -halfH + 30.dp)
    Seat.WEST -> DpOffset(-halfW + 40.dp, (-24).dp)
    Seat.EAST -> DpOffset(halfW - 40.dp, (-24).dp)
}

/**
 * Cartes qui volent du paquet (devant le donneur) vers chaque joueur, en tournoyant.
 * À afficher par-dessus la table tant que [progress] < [DealSequence.TOTAL].
 */
@Composable
fun DealFlights(progress: Float, dealer: Seat, modifier: Modifier = Modifier) {
    val order = remember(dealer) { DealSequence.order(dealer) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val halfW = maxWidth / 2
        val halfH = maxHeight / 2
        val deck = lerp(DpOffset(0.dp, 0.dp), seatTarget(dealer, halfW, halfH), 0.45f)

        // Paquet restant devant le donneur
        val remaining = (DealSequence.CARDS - ceil(progress).toInt()).coerceIn(0, DealSequence.CARDS)
        repeat(minOf(remaining, 8)) { k ->
            CardBackView(
                width = 56.dp,
                modifier = Modifier.align(Alignment.Center).offset(x = deck.x + (k * 1.5f).dp, y = deck.y - (k * 1.5f).dp),
            )
        }

        // Cartes en vol
        order.forEachIndexed { i, seat ->
            val f = progress - i
            if (f > 0f && f < DealSequence.FLIGHT) {
                val t = FastOutSlowInEasing.transform(f / DealSequence.FLIGHT)
                val pos = lerp(deck, seatTarget(seat, halfW, halfH), t)
                CardBackView(
                    width = 56.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = pos.x, y = pos.y)
                        .graphicsLayer {
                            rotationZ = t * 360f
                            val s = 1.1f - 0.35f * t
                            scaleX = s
                            scaleY = s
                        },
                )
            }
        }
    }
}
