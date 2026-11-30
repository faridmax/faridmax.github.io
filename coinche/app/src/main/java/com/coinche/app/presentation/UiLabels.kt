package com.coinche.app.presentation

import androidx.compose.ui.graphics.Color
import com.coinche.app.ui.theme.CardRed
import com.coinche.domain.model.Contract
import com.coinche.domain.model.Team
import com.coinche.domain.model.TrumpMode

/** « ♥ », « SA », « TA ». */
val TrumpMode.shortLabel: String
    get() = when (this) {
        is TrumpMode.Trump -> suit.symbol
        TrumpMode.NoTrump -> "SA"
        TrumpMode.AllTrump -> "TA"
    }

fun TrumpMode.labelColor(default: Color): Color =
    if (this is TrumpMode.Trump && suit.isRed) CardRed else default

/** « 120 ♥ Coinché ». */
val Contract.shortLabel: String
    get() = buildString {
        append(level.label).append(' ').append(trumpMode.shortLabel)
        if (isCoinched) append(' ').append(coincheLevel.label)
    }

/** Le joueur humain est toujours Nord-Sud. */
val Team.displayName: String
    get() = if (this == Team.NORTH_SOUTH) "Nous" else "Eux"
