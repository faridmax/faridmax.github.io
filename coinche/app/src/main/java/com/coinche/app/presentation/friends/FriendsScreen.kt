package com.coinche.app.presentation.friends

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coinche.app.presentation.common.ScreenScaffold
import com.coinche.app.presentation.components.AvatarImage
import com.coinche.app.presentation.menu.HomeViewModel
import com.coinche.app.presentation.menu.starsLabel
import com.coinche.app.ui.theme.Gold
import com.coinche.domain.multiplayer.FriendCode
import com.coinche.domain.multiplayer.PlayerProfile

/** Amis : mon code, ajout par code, demandes reçues, liste d'amis à inviter dans une partie. */
@Composable
fun FriendsScreen(viewModel: HomeViewModel, onInvite: (PlayerProfile) -> Unit, onBack: () -> Unit) {
    val myCode by viewModel.friendCode.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val requests by viewModel.requests.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var removing by remember { mutableStateOf<PlayerProfile?>(null) }
    val context = LocalContext.current
    fun submit() {
        viewModel.addFriend(input)
        input = ""
    }

    ScreenScaffold(title = "Amis", onBack = onBack) { padding ->
        Row(Modifier.fillMaxSize().padding(padding).imePadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                Modifier.width(290.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Votre code ami", style = MaterialTheme.typography.labelLarge)
                Text(
                    myCode ?: "Connexion…", color = MaterialTheme.colorScheme.primary, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                )
                OutlinedButton(
                    enabled = myCode != null,
                    onClick = {
                        val text = "Ajoute-moi sur Coinche ! Mon code ami : $myCode\nAppli : https://faridmax.github.io/coinche/"
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        context.startActivity(Intent.createChooser(send, "Partager mon code ami"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Partager mon code") }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.uppercase().filter(Char::isLetterOrDigit).take(FriendCode.LENGTH) },
                    label = { Text("Code ami de votre ami") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (input.length == FriendCode.LENGTH) submit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = ::submit, enabled = input.length == FriendCode.LENGTH, modifier = Modifier.fillMaxWidth()) {
                    Text("Ajouter un ami")
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (requests.isNotEmpty()) {
                    Text("Demandes reçues", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    requests.forEach { p ->
                        PlayerRow(p) {
                            TextButton(onClick = { viewModel.decline(p.id) }) { Text("Refuser") }
                            Button(onClick = { viewModel.accept(p.id) }) { Text("Accepter") }
                        }
                    }
                }
                Text("Mes amis (${friends.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                if (friends.isEmpty()) {
                    Text("Échangez vos codes ami : votre ami devra accepter la demande. Vous pourrez ensuite l'inviter à jouer ici.")
                }
                friends.forEach { p ->
                    PlayerRow(p) {
                        TextButton(onClick = { removing = p }) { Text("Retirer") }
                        Button(onClick = { onInvite(p) }) { Text("Inviter") }
                    }
                }
            }
        }
    }

    removing?.let { p ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Retirer ${p.name} ?") },
            text = { Text("Vous ne serez plus amis et ne pourrez plus vous inviter.") },
            confirmButton = { TextButton(onClick = { viewModel.remove(p.id); removing = null }) { Text("Retirer") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Annuler") } },
        )
    }
}

@Composable
fun PlayerRow(player: PlayerProfile, actions: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AvatarImage(player.avatar, Modifier.size(42.dp))
            Column(Modifier.weight(1f)) {
                Text(player.name, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(starsLabel(player.stars), color = Gold, fontSize = 13.sp, maxLines = 1)
            }
            actions()
        }
    }
}
