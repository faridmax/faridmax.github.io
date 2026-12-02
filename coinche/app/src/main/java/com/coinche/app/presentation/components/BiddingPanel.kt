package com.coinche.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.presentation.game.BidPanelUi
import com.coinche.app.presentation.shortLabel
import com.coinche.app.ui.theme.CardRed
import com.coinche.app.ui.theme.Gold
import com.coinche.app.ui.theme.Ink
import com.coinche.app.ui.theme.PanelBg
import com.coinche.app.ui.theme.PanelBorder
import com.coinche.domain.model.BidAction
import com.coinche.domain.model.ContractLevel
import com.coinche.domain.model.Seat
import com.coinche.domain.model.TrumpMode

/**
 * Panneau d'enchères, posé sur le tapis (la main reste visible dessous) :
 * 1. le palier (chips défilantes, le premier palier légal est présélectionné) ;
 * 2. la couleur (6 grosses tuiles ♥ ♦ ♠ ♣ SA TA) ;
 * 3. les actions : Passer, Coincher / Surcoincher, Annoncer.
 */
@Composable
fun BiddingPanel(
    panel: BidPanelUi,
    onBid: (BidAction) -> Unit,
    modifier: Modifier = Modifier,
    seatName: (Seat) -> String = { it.label },
) {
    val options = panel.options
    var level by remember(options.availableLevels) { mutableStateOf(options.availableLevels.firstOrNull()) }
    var mode by remember { mutableStateOf<TrumpMode?>(null) }

    Surface(
        modifier = modifier.width(430.dp),
        shape = RoundedCornerShape(16.dp),
        color = PanelBg,
        border = BorderStroke(1.dp, PanelBorder),
        contentColor = Color.White,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                panel.highest?.let { "Enchère en cours : ${it.action.label} (${seatName(it.seat)})" } ?: "À vous d'ouvrir les enchères",
                fontSize = 13.sp, color = Gold, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            if (options.canTake) {
                LazyRow(
                    state = rememberLazyListState(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    items(options.availableLevels) { lvl ->
                        LevelChip(lvl, selected = lvl == level) { level = lvl }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrumpMode.ALL.forEach { m ->
                        SuitTile(m, selected = m == mode, modifier = Modifier.weight(1f)) { mode = m }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onBid(BidAction.Pass) },
                    modifier = Modifier.weight(1f).height(40.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) { Text("Passer", fontWeight = FontWeight.Bold) }
                if (options.canCoinche) {
                    Button(
                        onClick = { onBid(BidAction.Coinche) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828), contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(40.dp),
                    ) { Text("Coincher", fontWeight = FontWeight.Bold) }
                }
                if (options.canSurcoinche) {
                    Button(
                        onClick = { onBid(BidAction.Surcoinche) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A1B9A), contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(40.dp),
                    ) { Text("Surcoincher", fontWeight = FontWeight.Bold) }
                }
                if (options.canTake) {
                    val l = level
                    val m = mode
                    Button(
                        onClick = { if (l != null && m != null) onBid(BidAction.Take(l, m)) },
                        enabled = l != null && m != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
                        modifier = Modifier.weight(1.3f).height(40.dp),
                    ) {
                        Text(
                            if (l != null && m != null) "Annoncer ${l.label} ${m.shortLabel}" else "Choisir une couleur",
                            fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelChip(level: ContractLevel, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(32.dp)
            .background(if (selected) Gold else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .border(1.dp, if (selected) Gold else Color.White.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(level.label, color = if (selected) Ink else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun SuitTile(mode: TrumpMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val symbolColor = if (mode is TrumpMode.Trump && mode.suit.isRed) CardRed else Ink
    Box(
        modifier
            .height(42.dp)
            .background(Color.White, RoundedCornerShape(8.dp))
            .border(if (selected) 3.dp else 1.dp, if (selected) Gold else Color(0xFFBDBDBD), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            mode.shortLabel, color = symbolColor, fontWeight = FontWeight.Bold,
            fontSize = if (mode is TrumpMode.Trump) 24.sp else 16.sp,
        )
    }
}
