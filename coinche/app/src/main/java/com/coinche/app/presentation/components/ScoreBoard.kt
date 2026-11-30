package com.coinche.app.presentation.components

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.presentation.labelColor
import com.coinche.app.presentation.shortLabel
import com.coinche.app.ui.theme.Gold
import com.coinche.app.ui.theme.PanelBg
import com.coinche.app.ui.theme.PanelBorder
import com.coinche.domain.model.Contract
import com.coinche.domain.model.PlayedCard
import com.coinche.domain.model.TeamScores

/** Panneau de score (coin haut droit) : objectif, points de la donne, total, contrat en cours. */
@Composable
fun ScorePanel(
    scores: TeamScores,
    roundPoints: TeamScores,
    targetScore: Int,
    contract: Contract?,
    takerName: String?,
    modifier: Modifier = Modifier,
    /** Points d'annonces retenus (après comparaison au premier pli). */
    announcementPoints: TeamScores? = null,
) {
    Surface(
        modifier = modifier.width(172.dp),
        shape = RoundedCornerShape(10.dp),
        color = PanelBg,
        border = BorderStroke(1.dp, PanelBorder),
        contentColor = Color.White,
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Partie en $targetScore", fontSize = 11.sp, color = Gold,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            ScoreRow("", "Nous", "Eux", header = true)
            ScoreRow("Donne", roundPoints.northSouth.toString(), roundPoints.eastWest.toString())
            announcementPoints?.let {
                ScoreRow("Annonces", it.northSouth.toString(), it.eastWest.toString())
            }
            HorizontalDivider(color = PanelBorder)
            val us by animateIntAsState(scores.northSouth, label = "us")
            val them by animateIntAsState(scores.eastWest, label = "them")
            ScoreRow("Total", "$us", "$them", bold = true)
            if (contract != null) {
                HorizontalDivider(color = PanelBorder)
                Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(contract.level.label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        contract.trumpMode.shortLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        color = contract.trumpMode.labelColor(Color.White).let { if (it == Color.White) it else Color(0xFFFF8A80) },
                    )
                    if (contract.isCoinched) Text("×${contract.multiplier}", color = Color(0xFFFF8A80), fontSize = 13.sp)
                    takerName?.let { Text("· $it", fontSize = 12.sp, color = Color(0xFFCFE6E2)) }
                }
            }
        }
    }
}

@Composable
private fun ScoreRow(label: String, us: String, them: String, header: Boolean = false, bold: Boolean = false) {
    val weight = if (bold || header) FontWeight.Bold else FontWeight.Normal
    val size = if (bold) 15.sp else 12.sp
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1.4f), fontSize = 11.sp, color = Color(0xFFCFE6E2), maxLines = 1, softWrap = false)
        Text(us, Modifier.weight(1f), fontWeight = weight, fontSize = size, textAlign = TextAlign.End)
        Text(them, Modifier.weight(1f), fontWeight = weight, fontSize = size, textAlign = TextAlign.End)
    }
}

/** Dernier pli joué (coin haut gauche), en mini-cartes. */
@Composable
fun LastTrickPanel(plays: List<PlayedCard>, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = PanelBg,
        border = BorderStroke(1.dp, PanelBorder),
        contentColor = Color.White,
    ) {
        Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Dernier pli", fontSize = 10.sp, color = Gold)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (plays.isEmpty()) {
                    Text("—", Modifier.padding(horizontal = 30.dp, vertical = 12.dp), color = Color(0x99FFFFFF))
                } else {
                    plays.forEach { PlayingCard(it.card, width = CardSize.Mini) }
                }
            }
        }
    }
}
