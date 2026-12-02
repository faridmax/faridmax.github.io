package com.coinche.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// Palette « verre » des cadres de l'accueil, partagée par les boutons et tous les menus.
val GlassText = Color(0xFFDFF6F8)
val GlassAccent = Color(0xFFBFE8EC)
val GlassBorder = Color(0xFF8DB4BA)
val GlassPanel = Color(0xFF3B616B)
val GlassPanelLight = Color(0xFF4C727C)
val GlassPlate = Color(0xFF25575F)
val GlassPlateDark = Color(0xFF1B444D)

val GlassFrameBrush = Brush.verticalGradient(listOf(Color(0xFF5B858D), GlassPanel, Color(0xFF40606A)))
val GlassPaneBrush = Brush.linearGradient(listOf(Color(0xFF7499A0), GlassPanelLight, Color(0xFF607E87)))
val GlassPaneBorder = Brush.verticalGradient(listOf(Color(0xFF9CC0C5), Color(0xFF6F929A)))
val GlassPlateBrush = Brush.verticalGradient(listOf(GlassPlateDark, GlassPlate, Color(0xFF26585F)))
val GlassPlateBorder = Brush.verticalGradient(listOf(Color(0xFF15363E), Color(0xFF4E7780)))

/** Fond des menus plein écran. */
val GlassScreenBrush = Brush.verticalGradient(listOf(Color(0xFF2D5E68), Color(0xFF17383F)))

fun Modifier.glassFrame(shape: Shape): Modifier = background(GlassFrameBrush, shape).border(1.dp, GlassBorder, shape)
fun Modifier.glassPane(shape: Shape): Modifier = background(GlassPaneBrush, shape).border(1.dp, GlassPaneBorder, shape)
fun Modifier.glassPlate(shape: Shape): Modifier = background(GlassPlateBrush, shape).border(1.dp, GlassPlateBorder, shape)
