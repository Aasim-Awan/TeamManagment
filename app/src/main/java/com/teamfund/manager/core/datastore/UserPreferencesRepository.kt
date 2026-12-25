package com.teamfund.manager.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.teamfund.manager.core.util.MessageLanguage
import com.teamfund.manager.core.util.PayAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "teamfund_preferences")

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.dataStore)

    private val KEY_ACTIVE_TEAM_ID = longPreferencesKey("active_team_id")
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode") // "LIGHT", "DARK", "SYSTEM"
    private val KEY_MESSAGE_LANGUAGE = stringPreferencesKey("message_language")
    private val KEY_LAST_BACKUP = longPreferencesKey("last_backup_at")
    private fun payAccountKey(teamId: Long) = stringPreferencesKey("$PAY_ACCOUNT_PREFIX$teamId")

    val activeTeamIdFlow: Flow<Long?> = dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_TEAM_ID]
    }

    val themeModeFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_THEME_MODE] ?: "SYSTEM"
    }

    suspend fun setActiveTeamId(teamId: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_TEAM_ID] = teamId
        }
    }

    suspend fun clearActiveTeamId() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_ACTIVE_TEAM_ID)
        }
    }

    suspend fun setThemeMode(themeMode: String) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = themeMode
        }
    }

    val messageLanguageFlow: Flow<MessageLanguage> = dataStore.data.map { prefs ->
        MessageLanguage.entries.find { it.name == prefs[KEY_MESSAGE_LANGUAGE] } ?: MessageLanguage.ENGLISH
    }

    suspend fun setMessageLanguage(language: MessageLanguage) {
        dataStore.edit { prefs -> prefs[KEY_MESSAGE_LANGUAGE] = language.name }
    }

    fun payAccountFlow(teamId: Long): Flow<PayAccount?> = dataStore.data.map { prefs ->
        PayAccount.decode(prefs[payAccountKey(teamId)])
    }

    suspend fun setPayAccount(teamId: Long, account: PayAccount?) {
        dataStore.edit { prefs ->
            if (account == null) prefs.remove(payAccountKey(teamId)) else prefs[payAccountKey(teamId)] = account.encode()
        }
    }

    /** Team ids start again after everything is deleted, so an old account must not reach a new team. */
    suspend fun clearPayAccounts() {
        dataStore.edit { prefs ->
            prefs.asMap().keys.filter { it.name.startsWith(PAY_ACCOUNT_PREFIX) }.forEach { prefs.remove(it) }
        }
    }

    val lastBackupFlow: Flow<Long?> = dataStore.data.map { it[KEY_LAST_BACKUP] }

    suspend fun setLastBackup(at: Long) {
        dataStore.edit { it[KEY_LAST_BACKUP] = at }
    }

    suspend fun clearLastBackup() {
        dataStore.edit { it.remove(KEY_LAST_BACKUP) }
    }

    /** Settings that belong in a backup, as text. */
    suspend fun export(): Map<String, String> = dataStore.data.first().asMap()
        .filterKeys { it != KEY_LAST_BACKUP }.entries.associate { (key, value) -> key.name to value.toString() }

    /** Only names this version knows are taken from a file. */
    suspend fun replace(settings: Map<String, String>) {
        dataStore.edit { prefs ->
            val lastBackup = prefs[KEY_LAST_BACKUP]
            prefs.clear()
            lastBackup?.let { prefs[KEY_LAST_BACKUP] = it }
            settings.forEach { (name, value) ->
                when {
                    name == KEY_ACTIVE_TEAM_ID.name -> value.toLongOrNull()?.let { prefs[KEY_ACTIVE_TEAM_ID] = it }
                    name == KEY_THEME_MODE.name || name == KEY_MESSAGE_LANGUAGE.name || name.startsWith(PAY_ACCOUNT_PREFIX) ->
                        prefs[stringPreferencesKey(name)] = value
                }
            }
        }
    }

    private companion object {
        const val PAY_ACCOUNT_PREFIX = "pay_account_"
    }
}
