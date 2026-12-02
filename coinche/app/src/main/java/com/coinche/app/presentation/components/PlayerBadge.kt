package com.coinche.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.presentation.game.SeatUi
import com.coinche.app.presentation.labelColor
import com.coinche.app.presentation.shortLabel
import com.coinche.app.ui.theme.Gold
import com.coinche.app.ui.theme.Ink
import com.coinche.app.ui.theme.NamePlate
import com.coinche.app.ui.theme.NamePlateDark
import com.coinche.domain.model.Card
import com.coinche.domain.model.Contract
import com.coinche.domain.model.Seat

/** Couleurs d'avatar par place (initiale sur fond coloré quand aucun portrait n'est connu). */
private fun avatarColors(seat: Seat): List<Color> = when (seat) {
    Seat.SOUTH -> listOf(Color(0xFF4F8FD9), Color(0xFF2A5C9E))
    Seat.NORTH -> listOf(Color(0xFF5CC3A0), Color(0xFF2E8064))
    Seat.EAST -> listOf(Color(0xFFF0A04B), Color(0xFFB8641E))
    Seat.WEST -> listOf(Color(0xFFB27CE0), Color(0xFF7344A8))
}

/**
 * Place d'un joueur : avatar rond (anneau doré pulsant quand c'est son tour, pastille « D » du donneur),
 * plaque de nom, badge du contrat s'il est preneur, et bulle d'enchère / d'annonce au-dessus.
 */
@Composable
fun PlayerSeatView(
    seat: SeatUi,
    bubble: String?,
    contract: Contract?,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 48.dp,
    /** false : la bulle est affichée ailleurs par l'écran (cas de Nord, bulle à gauche). */
    showBubble: Boolean = true,
    /** Cartes montrées pendant une annonce (Tierce, Carré…), affichées en éventail au-dessus du joueur. */
    shownCards: List<Card> = emptyList(),
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(visible = shownCards.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            val last = remember { mutableStateOf(shownCards) }
            if (shownCards.isNotEmpty()) last.value = shownCards
            Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
                last.value.forEach { PlayingCard(it, width = 36.dp, compact = true) }
            }
        }
        if (showBubble) SpeechBubble(bubble ?: seat.lastBid)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(seat, avatarSize)
            Column(Modifier.offset(x = (-8).dp), horizontalAlignment = Alignment.Start) {
                NamePlateView(seat.name)
                if (seat.isTaker && contract != null) ContractBadge(contract)
            }
        }
    }
}

@Composable
private fun Avatar(seat: SeatUi, size: Dp) {
    val pulse = rememberInfiniteTransition(label = "turn")
    val glow by pulse.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "glow",
    )
    Box {
        Box(
            Modifier
                .size(size)
                .drawBehind {
                    if (seat.isActive) {
                        drawCircle(Gold.copy(alpha = glow * 0.6f), radius = this.size.minDimension / 2 + 7.dp.toPx())
                    }
                }
                .background(Brush.linearGradient(avatarColors(seat.seat)), CircleShape)
                .border(if (seat.isActive) 3.dp else 2.dp, if (seat.isActive) Gold else Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val portrait = LocalSeatAvatars.current[seat.seat]
            if (portrait != null) {
                AvatarImage(portrait, Modifier.size(size - 4.dp))
            } else {
                Text(
                    seat.name.firstOrNull()?.uppercase() ?: "?",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.45f).sp,
                )
            }
        }
        if (seat.isDealer) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .size(18.dp)
                    .background(Color.White, CircleShape)
                    .border(1.dp, Ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("D", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun NamePlateView(name: String) {
    Box(
        Modifier
            .background(Brush.verticalGradient(listOf(NamePlate, NamePlateDark)), RoundedCornerShape(6.dp))
            .border(1.dp, Gold.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(start = 14.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
    ) {
        Text(name, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ContractBadge(contract: Contract) {
    Surface(
        modifier = Modifier.padding(start = 10.dp, top = 2.dp),
        shape = RoundedCornerShape(50),
        color = Color.White,
        border = BorderStroke(1.dp, Gold),
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 1.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(contract.level.label, color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(contract.trumpMode.shortLabel, color = contract.trumpMode.labelColor(Ink), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            if (contract.isCoinched) {
                Text("×${contract.multiplier}", color = Color(0xFFC62828), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun SpeechBubble(text: String?) {
    // On garde le dernier texte pendant l'animation de sortie.
    val shown = remember { mutableStateOf("") }
    if (text != null) shown.value = text
    AnimatedVisibility(visible = text != null, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
        Surface(
            modifier = Modifier.padding(bottom = 4.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            contentColor = Ink,
            shadowElevation = 3.dp,
        ) {
            Text(
                shown.value,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Main d'un bot vue de dos, en éventail, à moitié hors de l'écran (comme une vraie table).
 * [rotation] oriente l'éventail : 180° en haut, 90° / -90° sur les côtés.
 */
@Composable
fun OpponentBacks(count: Int, rotation: Float, modifier: Modifier = Modifier, cardWidth: Dp = CardSize.Back) {
    if (count == 0) return
    val step = cardWidth * 0.3f
    val width = cardWidth + step * (count - 1)
    Box(
        modifier
            .size(width, cardWidth * CardSize.RATIO)
            .graphicsLayer { rotationZ = rotation },
    ) {
        repeat(count) { i ->
            val angle = (i - (count - 1) / 2f) * 4f
            CardBackView(
                width = cardWidth,
                modifier = Modifier
                    .offset(x = step * i)
                    .graphicsLayer {
                        rotationZ = angle
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1.4f)
                    },
            )
        }
    }
}
