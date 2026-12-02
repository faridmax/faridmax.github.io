package com.coinche.app.presentation.menu

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.presentation.components.AvatarImage
import com.coinche.app.presentation.components.Avatars
import com.coinche.app.presentation.components.PlayingCard
import com.coinche.app.ui.theme.FaceFrame
import com.coinche.app.ui.theme.FeltBrush
import com.coinche.app.ui.theme.Gold
import com.coinche.app.ui.theme.Ink
import com.coinche.app.ui.theme.MatFill
import com.coinche.app.ui.theme.MatLine
import com.coinche.app.ui.theme.NamePlate
import com.coinche.app.ui.theme.NamePlateDark
import com.coinche.app.ui.theme.PanelBg
import com.coinche.app.ui.theme.PanelBorder
import com.coinche.domain.model.Card
import com.coinche.domain.model.Rank
import com.coinche.domain.model.Suit
import com.coinche.domain.settings.GameSettings

/**
 * Accueil posé sur la table de jeu : trois cadres d'entraînement contre l'IA (1000, 2000, 3000 points),
 * un cadre « En ligne entre amis » ; jetons en haut à droite, profil en bas à gauche, réglages en bas à droite.
 */
@Composable
fun MenuScreen(
    player: HomePlayer,
    tokens: Int?,
    pendingRequests: Int,
    canResume: Boolean,
    onResume: () -> Unit,
    onTraining: (targetScore: Int) -> Unit,
    onOnline: () -> Unit,
    onProfile: () -> Unit,
    onFriends: () -> Unit,
    onSettings: () -> Unit,
) {
    var buying by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(FeltBrush)) {
        // Le tapis de la table, en fond.
        Box(
            Modifier.fillMaxSize().padding(start = 46.dp, end = 46.dp, top = 56.dp, bottom = 30.dp)
                .background(MatFill, RoundedCornerShape(40.dp))
                .border(2.dp, MatLine, RoundedCornerShape(40.dp))
                .padding(5.dp)
                .border(1.dp, MatLine.copy(alpha = 0.2f), RoundedCornerShape(36.dp)),
        )
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                "Coinche", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 6.dp),
            )
            TokenPanel(tokens, onAdd = { buying = true }, modifier = Modifier.align(Alignment.TopEnd))

            Row(
                Modifier.align(Alignment.Center).offset(y = (-8).dp).fillMaxWidth().height(222.dp).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            ) {
                GameSettings.TARGET_SCORES.forEachIndexed { i, target ->
                    TableFrame(
                        title = "Entraînement", footer = "$target points",
                        onClick = { onTraining(target) }, modifier = Modifier.weight(1f).widthIn(max = 190.dp),
                    ) { RobotTeam(i + 1) }
                }
                TableFrame(
                    title = "En ligne", footer = "entre amis", highlighted = true,
                    onClick = onOnline, modifier = Modifier.weight(1f).widthIn(max = 190.dp),
                ) { FriendsArt(player.avatar) }
            }

            Row(
                Modifier.align(Alignment.BottomStart),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ProfileCircle(player, onProfile)
                Box {
                    RoundButton(Icons.Filled.Person, "", onFriends)
                    // Deuxième silhouette : « amis » et non « profil ».
                    Icon(
                        Icons.Filled.Person, contentDescription = "Amis", tint = Gold,
                        modifier = Modifier.align(Alignment.Center).offset(x = 9.dp, y = 5.dp).size(22.dp),
                    )
                    if (pendingRequests > 0) {
                        Box(
                            Modifier.align(Alignment.TopEnd).size(20.dp).background(Color(0xFFD0263A), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Text("$pendingRequests", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp) }
                    }
                }
            }
            if (canResume) {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
                    modifier = Modifier.align(Alignment.BottomCenter).height(46.dp),
                ) { Text("Reprendre la partie", fontWeight = FontWeight.Bold) }
            }
            RoundButton(Icons.Filled.Settings, "Réglages", onSettings, Modifier.align(Alignment.BottomEnd))
        }
    }

    if (buying) {
        AlertDialog(
            onDismissRequest = { buying = false },
            title = { Text("Acheter des jetons") },
            text = { Text("Option en développement. Les jetons sont fictifs et servent uniquement de mise dans les parties en ligne.") },
            confirmButton = { TextButton(onClick = { buying = false }) { Text("Fermer") } },
        )
    }
}

/** Grand cadre de sélection : fronton bordeaux, vitrine ivoire, filet doré. */
@Composable
private fun TableFrame(
    title: String,
    footer: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    art: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val zoom by animateFloatAsState(if (pressed) 0.95f else 1f, label = "frame")
    val shape = RoundedCornerShape(topStart = 60.dp, topEnd = 60.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
    Column(
        modifier.fillMaxHeight().scale(zoom).shadow(12.dp, shape)
            .background(Brush.verticalGradient(listOf(NamePlate, NamePlateDark)), shape)
            .border(if (highlighted) 4.dp else 2.dp, Gold, shape)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
            maxLines = 1, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        )
        Box(
            Modifier.fillMaxWidth().weight(1f).background(
                Brush.radialGradient(listOf(Color.White, FaceFrame, Color(0xFFE3CF9E))), RoundedCornerShape(10.dp),
            ),
            contentAlignment = Alignment.Center,
        ) { art() }
        Text(
            footer, color = Gold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 5.dp, bottom = 1.dp),
        )
    }
}

/** Un, deux ou trois robots selon la longueur de la partie. */
@Composable
private fun RobotTeam(count: Int) {
    Canvas(Modifier.fillMaxSize().padding(6.dp)) {
        val k = size.minDimension / 100f
        val left = (size.width - 100f * k) / 2
        val accents = listOf(Color(0xFF2E9C94), Color(0xFFD9822B), Color(0xFFC23A4E))
        drawContext.transform.translate(left, (size.height - 100f * k) / 2)
        scale(k, k, Offset.Zero) {
            with(Avatars) {
                when (count) {
                    1 -> robotHead(Offset(50f, 56f), 1.3f, accents[0])
                    2 -> {
                        robotHead(Offset(26f, 46f), 0.86f, accents[0])
                        robotHead(Offset(72f, 66f), 0.92f, accents[1])
                    }
                    else -> {
                        robotHead(Offset(50f, 33f), 0.82f, accents[2])
                        robotHead(Offset(21f, 74f), 0.82f, accents[0])
                        robotHead(Offset(79f, 74f), 0.82f, accents[1])
                    }
                }
            }
        }
        drawContext.transform.translate(-left, -(size.height - 100f * k) / 2)
    }
}

@Composable
private fun FriendsArt(mine: Int) {
    Box(contentAlignment = Alignment.Center) {
        listOf(Suit.HEARTS, Suit.SPADES).forEachIndexed { i, suit ->
            PlayingCard(
                Card(suit, Rank.ACE), width = 52.dp,
                modifier = Modifier.offset(x = (i * 30 - 15).dp, y = (-18).dp).graphicsLayer { rotationZ = i * 24f - 12f },
            )
        }
        val others = Avatars.opponents(mine)
        Row(Modifier.offset(y = 34.dp), horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
            listOf(others[0], mine, others[1]).forEach {
                AvatarImage(it, Modifier.size(50.dp).border(2.dp, Color.White, CircleShape))
            }
        }
    }
}

@Composable
private fun TokenPanel(tokens: Int?, onAdd: () -> Unit, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(50), color = PanelBg, border = BorderStroke(1.dp, PanelBorder), contentColor = Color.White) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            TokenIcon(Modifier.size(34.dp))
            Text(
                tokens?.toString() ?: "…", fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 66.dp).padding(horizontal = 10.dp),
            )
            Surface(onClick = onAdd, shape = CircleShape, color = Gold, contentColor = Ink, modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp) }
            }
        }
    }
}

/** Jeton : disque bordeaux cranté d'ivoire, carreau doré au centre. */
@Composable
fun TokenIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        drawCircle(NamePlate, r)
        repeat(6) { i ->
            rotate(i * 60f) { drawRect(FaceFrame, Offset(center.x - r * 0.16f, center.y - r), Size(r * 0.32f, r * 0.3f)) }
        }
        drawCircle(FaceFrame, r * 0.64f, style = Stroke(r * 0.08f))
        rotate(45f) {
            drawRoundRect(Gold, Offset(center.x - r * 0.28f, center.y - r * 0.28f), Size(r * 0.56f, r * 0.56f), CornerRadius(r * 0.06f))
        }
    }
}

/** Portrait du joueur et ses étoiles de mérite ; un appui ouvre le profil et les statistiques. */
@Composable
private fun ProfileCircle(player: HomePlayer, onClick: () -> Unit) {
    Row(
        Modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = "Profil", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarImage(player.avatar, Modifier.size(72.dp).border(3.dp, Gold, CircleShape).padding(2.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.width(104.dp)) {
            Text(player.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(starsLabel(player.stars), color = Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Jusqu'à 5 étoiles dessinées, puis un compteur. */
fun starsLabel(stars: Int): String = if (stars <= 5) "★".repeat(stars) else "★ × $stars"

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick, modifier = modifier.size(54.dp), shape = CircleShape,
        color = PanelBg, border = BorderStroke(1.5.dp, Gold), contentColor = Color.White,
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp)) }
    }
}
