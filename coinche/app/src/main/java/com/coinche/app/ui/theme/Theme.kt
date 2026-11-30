package com.coinche.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Tapis : bleu-vert, plus clair au centre (éclairage de table).
val Felt = Color(0xFF2E8A86)
val FeltDark = Color(0xFF145552)
val FeltBrush = Brush.radialGradient(listOf(Color(0xFF3FA39E), Felt, FeltDark), radius = 1400f)
val MatLine = Color(0x66FFFFFF)
val MatFill = Color(0x14000000)

// Panneaux d'information (score, dernier pli, enchères).
val PanelBg = Color(0xE60E3F3D)
val PanelBorder = Color(0x80E8D9A8)

// Plaques de nom.
val NamePlate = Color(0xFF8C2232)
val NamePlateDark = Color(0xFF5E1520)

// Accents
val Gold = Color(0xFFF2C14E)
val Ink = Color(0xFF1B1B1B)

// Cartes
val CardFace = Color(0xFFFFFDF7)
val CardRed = Color(0xFFD0263A)
val CardBlack = Color(0xFF1B1B1B)
val CardBack = Color(0xFF8C2232)
val CardBackDark = Color(0xFF5E1520)
val FaceFrame = Color(0xFFF6EBD0)

private val CoincheColors = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF3A2A00),
    secondary = Color(0xFF9AD0C8),
    onSecondary = Color(0xFF00332F),
    background = FeltDark,
    onBackground = Color.White,
    surface = Color(0xFF123D3A),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C504C),
    onSurfaceVariant = Color(0xFFCFE6E2),
)

@Composable
fun CoincheTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CoincheColors,
        typography = Typography(),
        content = content,
    )
}
