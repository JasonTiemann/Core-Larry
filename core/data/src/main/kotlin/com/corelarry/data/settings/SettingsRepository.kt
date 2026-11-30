package com.corelarry.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "core_larry_settings")

/** Preferences: which Health Connect record types are on, and the incremental-sync token. */
@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val store get() = context.dataStore

    private val enabledTypesKey = stringSetPreferencesKey("hc_enabled_types")
    private val tokenKey = stringPreferencesKey("hc_changes_token")
    private val tokenTypesKey = stringPreferencesKey("hc_changes_token_types")

    val enabledHealthTypes: Flow<Set<String>> = store.data.map { it[enabledTypesKey] ?: emptySet() }

    suspend fun setEnabledHealthTypes(types: Set<String>) {
        store.edit { it[enabledTypesKey] = types }
    }

    /** The token is only valid for the exact set of types it was created for. */
    suspend fun healthToken(): Pair<String, String>? {
        val prefs = store.data.first()
        val token = prefs[tokenKey] ?: return null
        return token to (prefs[tokenTypesKey] ?: "")
    }

    suspend fun saveHealthToken(token: String, typesKey: String) {
        store.edit {
            it[tokenKey] = token
            it[tokenTypesKey] = typesKey
        }
    }

    suspend fun clearHealthToken() {
        store.edit {
            it.remove(tokenKey)
            it.remove(tokenTypesKey)
        }
    }
}
