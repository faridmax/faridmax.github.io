package com.coinche.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.coinche.domain.repository.SettingsRepository
import com.coinche.domain.rules.GameRules
import com.coinche.domain.settings.GameSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Réglages persistés dans un DataStore Preferences (« settings.preferences_pb »). */
class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<GameSettings> = dataStore.data.map { it.toSettings() }

    override suspend fun update(transform: (GameSettings) -> GameSettings) {
        dataStore.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
    }

    private object Keys {
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val BOT_LEVEL = stringPreferencesKey("bot_level")
        val SPEED = stringPreferencesKey("speed")
        val TARGET_SCORE = intPreferencesKey("target_score")
        val SCORING_MODE = stringPreferencesKey("scoring_mode")
        val ANNOUNCEMENTS = booleanPreferencesKey("announcements_enabled")
        val AUTO_DECLARE = booleanPreferencesKey("auto_declare_announcements")
        val BELOTE_ALL_TRUMP = booleanPreferencesKey("belote_in_all_trump")
        val OVERBID_AFTER_COINCHE = booleanPreferencesKey("overbid_after_coinche")
        val PARTNER_MASTER_FREE = booleanPreferencesKey("partner_master_frees")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val MUSIC = booleanPreferencesKey("music_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val AVATAR = intPreferencesKey("avatar")
    }

    private fun Preferences.toSettings(): GameSettings {
        val defaults = GameSettings()
        val rules = defaults.rules
        return GameSettings(
            playerName = this[Keys.PLAYER_NAME] ?: defaults.playerName,
            botLevel = enumOrDefault(this[Keys.BOT_LEVEL], defaults.botLevel),
            speed = enumOrDefault(this[Keys.SPEED], defaults.speed),
            rules = GameRules(
                targetScore = this[Keys.TARGET_SCORE] ?: rules.targetScore,
                scoringMode = enumOrDefault(this[Keys.SCORING_MODE], rules.scoringMode),
                announcementsEnabled = this[Keys.ANNOUNCEMENTS] ?: rules.announcementsEnabled,
                autoDeclareAnnouncements = this[Keys.AUTO_DECLARE] ?: rules.autoDeclareAnnouncements,
                beloteInAllTrump = this[Keys.BELOTE_ALL_TRUMP] ?: rules.beloteInAllTrump,
                allowOverbidAfterCoinche = this[Keys.OVERBID_AFTER_COINCHE] ?: rules.allowOverbidAfterCoinche,
                partnerMasterFreesPlayer = this[Keys.PARTNER_MASTER_FREE] ?: rules.partnerMasterFreesPlayer,
            ),
            soundEnabled = this[Keys.SOUND] ?: defaults.soundEnabled,
            musicEnabled = this[Keys.MUSIC] ?: defaults.musicEnabled,
            hapticsEnabled = this[Keys.HAPTICS] ?: defaults.hapticsEnabled,
            avatar = this[Keys.AVATAR] ?: defaults.avatar,
        )
    }

    private fun MutablePreferences.write(s: GameSettings) {
        this[Keys.PLAYER_NAME] = s.playerName
        this[Keys.BOT_LEVEL] = s.botLevel.name
        this[Keys.SPEED] = s.speed.name
        this[Keys.TARGET_SCORE] = s.rules.targetScore
        this[Keys.SCORING_MODE] = s.rules.scoringMode.name
        this[Keys.ANNOUNCEMENTS] = s.rules.announcementsEnabled
        this[Keys.AUTO_DECLARE] = s.rules.autoDeclareAnnouncements
        this[Keys.BELOTE_ALL_TRUMP] = s.rules.beloteInAllTrump
        this[Keys.OVERBID_AFTER_COINCHE] = s.rules.allowOverbidAfterCoinche
        this[Keys.PARTNER_MASTER_FREE] = s.rules.partnerMasterFreesPlayer
        this[Keys.SOUND] = s.soundEnabled
        this[Keys.MUSIC] = s.musicEnabled
        this[Keys.HAPTICS] = s.hapticsEnabled
        this[Keys.AVATAR] = s.avatar
    }

    companion object {
        /** À n'appeler qu'une fois par processus (singleton Koin) : un seul DataStore par fichier. */
        fun create(context: Context): DataStoreSettingsRepository =
            DataStoreSettingsRepository(
                PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") },
            )
    }
}

/** Valeur d'enum lue en base, ou [default] si absente ou inconnue (enum renommé entre deux versions). */
internal inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
