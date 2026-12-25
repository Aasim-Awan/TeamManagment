package com.teamfund.manager.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.teamfund.manager.core.util.MessageLanguage
import com.teamfund.manager.core.util.PayAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "teamfund_preferences")

class UserPreferencesRepository(private val context: Context) {

    private val KEY_ACTIVE_TEAM_ID = longPreferencesKey("active_team_id")
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode") // "LIGHT", "DARK", "SYSTEM"
    private val KEY_MESSAGE_LANGUAGE = stringPreferencesKey("message_language")
    private fun payAccountKey(teamId: Long) = stringPreferencesKey("$PAY_ACCOUNT_PREFIX$teamId")

    val activeTeamIdFlow: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_TEAM_ID]
    }

    val themeModeFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_THEME_MODE] ?: "SYSTEM"
    }

    suspend fun setActiveTeamId(teamId: Long) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_TEAM_ID] = teamId
        }
    }

    suspend fun clearActiveTeamId() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_ACTIVE_TEAM_ID)
        }
    }

    suspend fun setThemeMode(themeMode: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = themeMode
        }
    }

    val messageLanguageFlow: Flow<MessageLanguage> = context.dataStore.data.map { prefs ->
        MessageLanguage.entries.find { it.name == prefs[KEY_MESSAGE_LANGUAGE] } ?: MessageLanguage.ENGLISH
    }

    suspend fun setMessageLanguage(language: MessageLanguage) {
        context.dataStore.edit { prefs -> prefs[KEY_MESSAGE_LANGUAGE] = language.name }
    }

    fun payAccountFlow(teamId: Long): Flow<PayAccount?> = context.dataStore.data.map { prefs ->
        PayAccount.decode(prefs[payAccountKey(teamId)])
    }

    suspend fun setPayAccount(teamId: Long, account: PayAccount?) {
        context.dataStore.edit { prefs ->
            if (account == null) prefs.remove(payAccountKey(teamId)) else prefs[payAccountKey(teamId)] = account.encode()
        }
    }

    /** Team ids start again after everything is deleted, so an old account must not reach a new team. */
    suspend fun clearPayAccounts() {
        context.dataStore.edit { prefs ->
            prefs.asMap().keys.filter { it.name.startsWith(PAY_ACCOUNT_PREFIX) }.forEach { prefs.remove(it) }
        }
    }

    private companion object {
        const val PAY_ACCOUNT_PREFIX = "pay_account_"
    }
}
