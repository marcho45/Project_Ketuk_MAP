package com.chat.ketukprojectmap.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.ketukUserPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ketuk_user_preferences"
)

data class UserPreferences(
    val userId: String? = null,
    val userEmail: String? = null,
    val userName: String? = null,
    val userRole: String? = null,
    val activeElderId: String? = null,
    val isDarkMode: Boolean = false,
    val lastSyncedAt: Long = 0L
)

class UserPreferencesDataStore(context: Context) {

    private val dataStore = context.applicationContext.ketukUserPreferencesDataStore

    val userPreferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                userId = prefs[KEY_USER_ID],
                userEmail = prefs[KEY_USER_EMAIL],
                userName = prefs[KEY_USER_NAME],
                userRole = prefs[KEY_USER_ROLE],
                activeElderId = prefs[KEY_ACTIVE_ELDER_ID],
                isDarkMode = prefs[KEY_IS_DARK_MODE] ?: false,
                lastSyncedAt = prefs[KEY_LAST_SYNCED_AT] ?: 0L
            )
        }

    suspend fun saveUserSession(
        userId: String,
        userEmail: String?,
        userName: String?,
        userRole: String?
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_USER_ID] = userId
            if (userEmail != null) prefs[KEY_USER_EMAIL] = userEmail else prefs.remove(KEY_USER_EMAIL)
            if (userName != null) prefs[KEY_USER_NAME] = userName else prefs.remove(KEY_USER_NAME)
            if (userRole != null) prefs[KEY_USER_ROLE] = userRole else prefs.remove(KEY_USER_ROLE)
        }
    }

    suspend fun updateUserRole(role: String?) {
        dataStore.edit { prefs ->
            if (role != null) prefs[KEY_USER_ROLE] = role else prefs.remove(KEY_USER_ROLE)
        }
    }

    suspend fun setActiveElderId(elderId: String?) {
        dataStore.edit { prefs ->
            if (elderId != null) prefs[KEY_ACTIVE_ELDER_ID] = elderId else prefs.remove(KEY_ACTIVE_ELDER_ID)
        }
    }

    suspend fun setDarkMode(isDarkMode: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_IS_DARK_MODE] = isDarkMode
        }
    }

    suspend fun setLastSyncedAt(epochMillis: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_SYNCED_AT] = epochMillis
        }
    }

    /** Menghapus sesi akun saat logout, namun mempertahankan preferensi tema gelap. */
    suspend fun clearSession() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USER_EMAIL)
            prefs.remove(KEY_USER_NAME)
            prefs.remove(KEY_USER_ROLE)
            prefs.remove(KEY_ACTIVE_ELDER_ID)
            prefs.remove(KEY_LAST_SYNCED_AT)
        }
    }

    companion object {
        private val KEY_USER_ID = stringPreferencesKey("user_id")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_USER_ROLE = stringPreferencesKey("user_role")
        private val KEY_ACTIVE_ELDER_ID = stringPreferencesKey("active_elder_id")
        private val KEY_IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
        private val KEY_LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
    }
}
