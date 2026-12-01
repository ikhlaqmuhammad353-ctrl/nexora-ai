package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.nexoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexora_settings")

class DataStorePrefs(private val context: Context) {
    private val darkThemeKey = booleanPreferencesKey("dark_theme")
    private val activeModelKey = stringPreferencesKey("active_model")
    private val preferNavigationRailKey = booleanPreferencesKey("prefer_navigation_rail")
    private val smartTokenSaverKey = booleanPreferencesKey("smart_token_saver")
    private val responseCacheEnabledKey = booleanPreferencesKey("response_cache_enabled")
    private val activeLlmProviderKey = stringPreferencesKey("active_llm_provider")
    private val providerKeyPrefix = "provider_secret_"
    private val providerPoolPrefix = "provider_pool_"

    val isDarkTheme: Flow<Boolean> = context.nexoraDataStore.data.map { prefs ->
        prefs[darkThemeKey] ?: true
    }

    val activeModel: Flow<String> = context.nexoraDataStore.data.map { prefs ->
        prefs[activeModelKey] ?: "gemini-3.8-flash"
    }

    val preferNavigationRail: Flow<Boolean> = context.nexoraDataStore.data.map { prefs ->
        prefs[preferNavigationRailKey] ?: false
    }

    val smartTokenSaverEnabled: Flow<Boolean> = context.nexoraDataStore.data.map { prefs ->
        prefs[smartTokenSaverKey] ?: true
    }

    val responseCacheEnabled: Flow<Boolean> = context.nexoraDataStore.data.map { prefs ->
        prefs[responseCacheEnabledKey] ?: true
    }

    val activeLlmProviderId: Flow<String> = context.nexoraDataStore.data.map { prefs ->
        prefs[activeLlmProviderKey] ?: "gemini_ai_logic"
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.nexoraDataStore.edit { prefs ->
            prefs[darkThemeKey] = enabled
        }
    }

    suspend fun setActiveModel(modelName: String) {
        context.nexoraDataStore.edit { prefs ->
            prefs[activeModelKey] = modelName
        }
    }

    suspend fun setPreferNavigationRail(enabled: Boolean) {
        context.nexoraDataStore.edit { prefs ->
            prefs[preferNavigationRailKey] = enabled
        }
    }

    suspend fun setSmartTokenSaverEnabled(enabled: Boolean) {
        context.nexoraDataStore.edit { prefs ->
            prefs[smartTokenSaverKey] = enabled
        }
    }

    suspend fun setResponseCacheEnabled(enabled: Boolean) {
        context.nexoraDataStore.edit { prefs ->
            prefs[responseCacheEnabledKey] = enabled
        }
    }

    suspend fun setActiveLlmProviderId(providerId: String) {
        context.nexoraDataStore.edit { prefs ->
            prefs[activeLlmProviderKey] = providerId
        }
    }

    suspend fun saveProviderToken(providerId: String, token: String) {
        val parsedKeys = parseKeyList(token)
        val singleKey = stringPreferencesKey("$providerKeyPrefix$providerId")
        val poolKey = stringPreferencesKey("$providerPoolPrefix$providerId")
        context.nexoraDataStore.edit { prefs ->
            if (parsedKeys.isEmpty()) {
                prefs.remove(singleKey)
                prefs.remove(poolKey)
            } else {
                prefs[singleKey] = parsedKeys.first()
                prefs[poolKey] = parsedKeys.joinToString("\n")
            }
        }
    }

    suspend fun getProviderToken(providerId: String): String? {
        return getProviderKeyPool(providerId).firstOrNull()
    }

    suspend fun getProviderKeyPool(providerId: String): List<String> {
        val snapshot = context.nexoraDataStore.data.first()
        val poolRaw = snapshot[stringPreferencesKey("$providerPoolPrefix$providerId")]
        val singleRaw = snapshot[stringPreferencesKey("$providerKeyPrefix$providerId")]
        return parseKeyList(poolRaw ?: singleRaw.orEmpty())
    }

    suspend fun getProviderPoolSummary(providerIds: List<String>): Map<String, Int> {
        val snapshot = context.nexoraDataStore.data.first()
        return providerIds.associateWith { id ->
            val poolRaw = snapshot[stringPreferencesKey("$providerPoolPrefix$id")]
            val singleRaw = snapshot[stringPreferencesKey("$providerKeyPrefix$id")]
            parseKeyList(poolRaw ?: singleRaw.orEmpty()).size
        }
    }

    companion object {
        fun parseKeyList(raw: String): List<String> =
            raw.split('\n', ',', ';')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
    }
}
