package com.coinche.app.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.coinche.app.ui.theme.GlassFrameBrush
import com.coinche.app.ui.theme.GlassScreenBrush
import com.coinche.app.ui.theme.GlassText

/** Écran secondaire (Réglages, Statistiques, Règles) avec une barre « ← Retour ». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = Modifier.background(GlassScreenBrush),
        containerColor = Color.Transparent,
        contentColor = GlassText,
        topBar = {
            TopAppBar(
                modifier = Modifier.background(GlassFrameBrush),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(title) },
                navigationIcon = { TextButton(onClick = onBack) { Text("← Retour") } },
            )
        },
        content = content,
    )
}
