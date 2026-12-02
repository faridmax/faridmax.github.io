package com.coinche.app.presentation.menu

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.presentation.components.AvatarImage
import com.coinche.app.ui.theme.FaceFrame
import com.coinche.app.ui.theme.FeltBrush
import com.coinche.app.ui.theme.GlassAccent
import com.coinche.app.ui.theme.GlassPlateDark
import com.coinche.app.ui.theme.GlassText
import com.coinche.app.ui.theme.Gold
import com.coinche.app.ui.theme.glassFrame
import com.coinche.app.ui.theme.glassPane
import com.coinche.app.ui.theme.glassPlate
import com.coinche.app.ui.theme.Ink
import com.coinche.app.ui.theme.MatFill
import com.coinche.app.ui.theme.MatLine
import com.coinche.app.ui.theme.NamePlate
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
            Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 60.dp)
                .background(MatFill, RoundedCornerShape(40.dp))
                .border(2.dp, MatLine, RoundedCornerShape(40.dp))
                .padding(5.dp)
                .border(1.dp, MatLine.copy(alpha = 0.2f), RoundedCornerShape(36.dp)),
        )
        // Centrés sur l'écran entier, sans tenir compte de l'encoche ni des barres.
        Row(
            Modifier.align(Alignment.Center).fillMaxWidth().height(206.dp).padding(horizontal = 64.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
        ) {
            val frame = Modifier.weight(1f, fill = false).width(148.dp)
            GameSettings.TARGET_SCORES.forEachIndexed { i, target ->
                TableFrame(FrameScene.entries[i], "$target", { onTraining(target) }, frame)
            }
            TableFrame(FrameScene.GLOBE, "Amis", onOnline, frame)
        }

        if (canResume) {
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Ink),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).height(46.dp),
            ) { Text("Reprendre la partie", fontWeight = FontWeight.Bold) }
        }

        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                "Coinche", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 6.dp),
            )
            TokenPanel(tokens, onAdd = { buying = true }, modifier = Modifier.align(Alignment.TopEnd))

            Row(
                Modifier.align(Alignment.BottomStart),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ProfileCircle(player, onProfile)
                Box {
                    SquareButton(Icons.Filled.Person, "", onFriends)
                    // Deuxième silhouette : « amis » et non « profil ».
                    Icon(
                        Icons.Filled.Person, contentDescription = "Amis", tint = GlassPlateDark,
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
            SquareButton(Icons.Filled.Settings, "Réglages", onSettings, Modifier.align(Alignment.BottomEnd))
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

/** Cadre en verre dépoli : double bordure arrondie, titre clair, illustration, et plaque de score encastrée. */
@Composable
private fun TableFrame(
    scene: FrameScene,
    footer: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val zoom by animateFloatAsState(if (pressed) 0.95f else 1f, label = "frame")
    val outer = RoundedCornerShape(12.dp)
    val inner = RoundedCornerShape(7.dp)
    Column(
        modifier.fillMaxHeight().scale(zoom).shadow(14.dp, outer)
            .glassFrame(outer)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().weight(1f).glassPane(inner),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                scene.title, color = GlassText, fontSize = 20.sp, maxLines = 1,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(1f, 5f), 7f)),
                modifier = Modifier.padding(top = 7.dp),
            )
            FrameSceneArt(scene, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 6.dp, vertical = 5.dp))
        }
        Box(
            Modifier.fillMaxWidth().height(36.dp).glassPlate(inner),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                footer, color = GlassText, fontSize = 21.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(1f, 4f), 5f)),
            )
        }
    }
}

@Composable
private fun TokenPanel(tokens: Int?, onAdd: () -> Unit, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = Color.Transparent, contentColor = GlassText) {
        Row(Modifier.glassFrame(RoundedCornerShape(12.dp)).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            TokenIcon(Modifier.size(34.dp))
            Text(
                tokens?.toString() ?: "…", fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 66.dp).padding(horizontal = 10.dp),
            )
            Surface(onClick = onAdd, shape = RoundedCornerShape(9.dp), color = Gold, contentColor = Ink, modifier = Modifier.size(38.dp)) {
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
        Box(Modifier.size(width = 104.dp, height = 76.dp)) {
            AvatarImage(player.avatar, Modifier.size(74.dp).border(3.dp, Gold, CircleShape).padding(2.dp))
            StarBadge(player.stars, 52.dp, Modifier.align(Alignment.BottomEnd).offset(y = 4.dp))
        }
        Spacer(Modifier.width(4.dp))
        Text(
            player.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.width(88.dp),
        )
    }
}

/** Jusqu'à 5 étoiles dessinées, puis un compteur. */
fun starsLabel(stars: Int): String = if (stars <= 5) "★".repeat(stars) else "★ × $stars"

/** Bouton carré, en verre comme les cadres. */
@Composable
private fun SquareButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Surface(onClick = onClick, modifier = modifier.size(56.dp), shape = shape, color = Color.Transparent, contentColor = GlassText, shadowElevation = 8.dp) {
        Box(Modifier.glassFrame(shape).padding(5.dp).glassPane(RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp))
        }
    }
}
