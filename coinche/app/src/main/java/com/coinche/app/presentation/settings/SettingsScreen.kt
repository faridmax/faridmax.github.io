package com.coinche.app.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coinche.app.presentation.common.ScreenScaffold
import com.coinche.domain.ai.BotLevel
import com.coinche.domain.rules.ScoringMode
import com.coinche.domain.settings.GameSettings
import com.coinche.domain.settings.GameSpeed
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onRules: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val rules = settings.rules

    ScreenScaffold(title = "Réglages", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = onRules, modifier = Modifier.fillMaxWidth()) { Text("Règles du jeu") }
            Text("Les changements s'appliquent à la prochaine partie.", style = MaterialTheme.typography.bodySmall)

            Section("Joueur")
            // Saisie locale, enregistrée à chaque frappe ; on reprend la valeur stockée tant que
            // l'utilisateur n'a pas commencé à taper (le DataStore se charge après le premier affichage).
            var name by remember { mutableStateOf(settings.playerName) }
            var edited by remember { mutableStateOf(false) }
            LaunchedEffect(settings.playerName) { if (!edited) name = settings.playerName }
            OutlinedTextField(
                value = name,
                onValueChange = {
                    edited = true
                    name = it.take(GameSettings.MAX_NAME_LENGTH)
                    viewModel.setPlayerName(name)
                },
                label = { Text("Votre nom") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )

            Section("Adversaires")
            ChipRow(BotLevel.entries, settings.botLevel, { it.label }) { level ->
                viewModel.update { it.copy(botLevel = level) }
            }
            Text("Vitesse de jeu", style = MaterialTheme.typography.labelLarge)
            ChipRow(GameSpeed.entries, settings.speed, { it.label }) { speed ->
                viewModel.update { it.copy(speed = speed) }
            }

            Section("Confort")
            Toggle("Musique", settings.musicEnabled) { v -> viewModel.update { it.copy(musicEnabled = v) } }
            Toggle("Sons", settings.soundEnabled) { v -> viewModel.update { it.copy(soundEnabled = v) } }
            Toggle("Vibrations", settings.hapticsEnabled) { v -> viewModel.update { it.copy(hapticsEnabled = v) } }

            Section("Partie")
            Text("Partie en", style = MaterialTheme.typography.labelLarge)
            ChipRow(GameSettings.TARGET_SCORES, rules.targetScore, { "$it" }) { target ->
                viewModel.updateRules { it.copy(targetScore = target) }
            }
            Text("Comptage des points", style = MaterialTheme.typography.labelLarge)
            ScoringOption(
                "Points faits + contrat",
                "Chaque équipe marque ses points ; le preneur ajoute son contrat. Chute : 160 + contrat à la défense.",
                rules.scoringMode == ScoringMode.POINTS_PLUS_CONTRACT,
            ) { viewModel.updateRules { it.copy(scoringMode = ScoringMode.POINTS_PLUS_CONTRACT) } }
            ScoringOption(
                "Contrat seul",
                "On ne marque que la valeur du contrat (x2 / x4 si coinché).",
                rules.scoringMode == ScoringMode.ANNOUNCED_ONLY,
            ) { viewModel.updateRules { it.copy(scoringMode = ScoringMode.ANNOUNCED_ONLY) } }

            Section("Variantes")
            Toggle("Annonces (tierce, cinquante, cent, carrés)", rules.announcementsEnabled) { v ->
                viewModel.updateRules { it.copy(announcementsEnabled = v) }
            }
            if (rules.announcementsEnabled) {
                Toggle("Déclarer mes annonces automatiquement", rules.autoDeclareAnnouncements) { v ->
                    viewModel.updateRules { it.copy(autoDeclareAnnouncements = v) }
                }
            }
            Toggle("Belote dans chaque couleur en Tout Atout", rules.beloteInAllTrump) { v ->
                viewModel.updateRules { it.copy(beloteInAllTrump = v) }
            }
            Toggle("Surenchère possible après une coinche", rules.allowOverbidAfterCoinche) { v ->
                viewModel.updateRules { it.copy(allowOverbidAfterCoinche = v) }
            }
            Toggle("Partenaire maître : pas d'obligation de couper", rules.partnerMasterFreesPlayer) { v ->
                viewModel.updateRules { it.copy(partnerMasterFreesPlayer = v) }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChipRow(values: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label(value)) })
        }
    }
}

@Composable
private fun ScoringOption(title: String, description: String, selected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
