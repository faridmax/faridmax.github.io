package com.coinche.app.presentation.online

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coinche.app.ui.theme.GlassScreenBrush
import com.coinche.app.ui.theme.GlassAccent
import com.coinche.app.ui.theme.Ink
import com.coinche.app.ui.theme.MatFill
import com.coinche.app.ui.theme.MatLine
import com.coinche.app.ui.theme.NamePlate
import com.coinche.app.ui.theme.GlassPanel
import com.coinche.app.ui.theme.GlassBorder
import com.coinche.domain.model.Seat
import com.coinche.domain.model.Team
import com.coinche.domain.multiplayer.PlayerProfile
import com.coinche.domain.multiplayer.RoomState
import com.coinche.app.presentation.friends.PlayerRow
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.remember

private val NsColor = Color(0xFF4F8FD9)
private val EwColor = Color(0xFFF0A04B)
private val SlotButtonPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)

/**
 * Salle d'attente : code à partager, choix des places (Nord-Sud face à face contre Est-Ouest),
 * liste des joueurs connectés, et lancement par l'hôte.
 */
@Composable
fun LobbyScreen(
    lobby: RoomState.Lobby,
    onSelectSeat: (Seat?) -> Unit,
    onStart: (fillWithBots: Boolean) -> Unit,
    onLeave: () -> Unit,
    friends: List<PlayerProfile>,
    onInviteFriend: (PlayerProfile) -> Unit,
) {
    val room = lobby.room
    var fillWithBots by rememberSaveable { mutableStateOf(true) }
    Row(
        Modifier.fillMaxSize().background(GlassScreenBrush).safeDrawingPadding().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ---------------------------------------------------------------- Code + joueurs
        Panel(Modifier.width(200.dp).fillMaxHeight()) {
            TextButton(onClick = onLeave) { Text("← Quitter le salon", color = Color.White) }
            Text("Code du salon", color = Color(0xFFCFE6E2), fontSize = 12.sp)
            Text(
                room.code.value, color = GlassAccent, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace, letterSpacing = 4.sp,
            )
            val context = LocalContext.current
            OutlinedButton(
                onClick = {
                    val text = "Rejoins ma partie de Coinche ! Code : ${room.code.value}\n" +
                        "Appli : https://faridmax.github.io/coinche/"
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, "Inviter des amis"))
                },
                border = BorderStroke(1.dp, GlassAccent),
                contentPadding = SlotButtonPadding,
                modifier = Modifier.fillMaxWidth().height(34.dp),
            ) { Text("Partager le code", color = GlassAccent) }
            var choosingFriend by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = { choosingFriend = true },
                border = BorderStroke(1.dp, GlassAccent),
                contentPadding = SlotButtonPadding,
                modifier = Modifier.fillMaxWidth().height(34.dp),
            ) { Text("Inviter un ami", color = GlassAccent) }
            if (choosingFriend) {
                AlertDialog(
                    onDismissRequest = { choosingFriend = false },
                    title = { Text("Inviter un ami") },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (friends.isEmpty()) Text("Ajoutez d'abord des amis depuis l'accueil, ou partagez le code du salon.")
                            friends.forEach { f ->
                                val here = room.members.any { it.playerId == f.id }
                                PlayerRow(f) {
                                    Button(onClick = { onInviteFriend(f) }, enabled = !here) { Text(if (here) "Présent" else "Inviter") }
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { choosingFriend = false }) { Text("Fermer") } },
                )
            }
            Spacer(Modifier.height(6.dp))
            Text("Joueurs (${room.members.size})", color = Color(0xFFCFE6E2), fontSize = 12.sp)
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                room.members.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(9.dp).background(if (m.online) Color(0xFF66BB6A) else Color(0xFF9E9E9E), CircleShape))
                        val seat = room.seatOf(m.playerId)?.label ?: "sans place"
                        val host = if (m.playerId == room.hostId) " ★" else ""
                        Text("${m.name}$host · $seat", color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }

        // ---------------------------------------------------------------- Table et places
        // Nord en haut, Ouest | tapis | Est au milieu, Sud en bas : rien ne se chevauche, même sur un écran étroit.
        Column(
            Modifier.weight(1f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            SeatSlot(Seat.NORTH, lobby, onSelectSeat, Modifier)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SeatSlot(Seat.WEST, lobby, onSelectSeat, Modifier)
                Box(
                    Modifier
                        .weight(1f)
                        .height(96.dp)
                        .background(MatFill, RoundedCornerShape(14.dp))
                        .border(2.dp, MatLine, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("N-S", color = NsColor, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                        Text("contre", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
                        Text("E-O", color = EwColor, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                    }
                }
                SeatSlot(Seat.EAST, lobby, onSelectSeat, Modifier)
            }
            SeatSlot(Seat.SOUTH, lobby, onSelectSeat, Modifier)
        }

        // ---------------------------------------------------------------- Lancement
        Panel(Modifier.width(190.dp).fillMaxHeight()) {
            Text("Mise : 1 jeton · Pot : 4 jetons", color = Color(0xFFCFE6E2), fontSize = 12.sp)
            if (lobby.isHost) {
                Text("Vous êtes l'hôte", color = GlassAccent, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bots sur les places libres", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Switch(
                        checked = fillWithBots, onCheckedChange = { fillWithBots = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = GlassAccent),
                    )
                }
                val canStart = room.canStart(lobby.me, fillWithBots)
                Button(
                    onClick = { onStart(fillWithBots) }, enabled = canStart,
                    colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Ink),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Lancer la partie", fontWeight = FontWeight.Bold) }
                Text(
                    when {
                        lobby.mySeat == null -> "Choisissez d'abord votre place."
                        !fillWithBots && !canStart -> "Il faut 4 joueurs assis (ou activer les bots)."
                        else -> "${room.humanCount} joueur(s) assis, ${4 - room.humanCount} bot(s)."
                    },
                    color = Color(0xFFCFE6E2), fontSize = 12.sp,
                )
            } else {
                Text("En attente de l'hôte…", color = GlassAccent, fontWeight = FontWeight.Bold)
                Text(
                    if (lobby.mySeat == null) "Choisissez une place autour de la table."
                    else "Vous êtes assis en ${lobby.mySeat!!.label}. La partie démarrera quand l'hôte la lancera.",
                    color = Color(0xFFCFE6E2), fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun SeatSlot(seat: Seat, lobby: RoomState.Lobby, onSelect: (Seat?) -> Unit, modifier: Modifier) {
    val occupant = lobby.room.seats[seat]?.takeIf { it.playerId != null }
    val mine = lobby.mySeat == seat
    val teamColor = if (seat.team == Team.NORTH_SOUTH) NsColor else EwColor
    Surface(
        modifier = modifier.width(112.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (mine) NamePlate else GlassPanel,
        border = BorderStroke(if (mine) 2.dp else 1.dp, if (mine) GlassAccent else teamColor),
        contentColor = Color.White,
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(seat.label, color = teamColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            when {
                mine -> {
                    Text("Vous", fontWeight = FontWeight.Bold)
                    TextButton(onClick = { onSelect(null) }, contentPadding = SlotButtonPadding, modifier = Modifier.height(28.dp)) {
                        Text("Se lever", color = GlassAccent, fontSize = 12.sp)
                    }
                }
                occupant != null -> Text(occupant.name, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1)
                else -> TextButton(onClick = { onSelect(seat) }, contentPadding = SlotButtonPadding, modifier = Modifier.height(32.dp)) {
                    Text("S'asseoir", color = GlassAccent, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Panel(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = GlassPanel,
        border = BorderStroke(1.dp, GlassBorder),
        contentColor = Color.White,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
