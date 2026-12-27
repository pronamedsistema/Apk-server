package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.serverSettingsDataStore by preferencesDataStore(name = "web_server_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val PORT = intPreferencesKey("port")
        val BIND_MODE = stringPreferencesKey("bind_mode")
        val DIRECTORY_LISTING = booleanPreferencesKey("directory_listing")
        val SPA_FALLBACK = booleanPreferencesKey("spa_fallback")
        val CORS_ENABLED = booleanPreferencesKey("cors_enabled")
        val CACHE_ENABLED = booleanPreferencesKey("cache_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<ServerSettings> = context.serverSettingsDataStore.data.map { prefs ->
        val rawPort = prefs[Keys.PORT] ?: 8080
        val port = rawPort.coerceIn(MIN_PORT, MAX_PORT)
        val bindMode = runCatching {
            BindMode.valueOf(prefs[Keys.BIND_MODE] ?: BindMode.ALL_INTERFACES.name)
        }.getOrDefault(BindMode.ALL_INTERFACES)
        val themeMode = runCatching {
            ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)

        ServerSettings(
            port = port,
            bindMode = bindMode,
            directoryListing = prefs[Keys.DIRECTORY_LISTING] ?: true,
            spaFallback = prefs[Keys.SPA_FALLBACK] ?: false,
            corsEnabled = prefs[Keys.CORS_ENABLED] ?: false,
            cacheEnabled = prefs[Keys.CACHE_ENABLED] ?: true,
            themeMode = themeMode
        )
    }

    suspend fun updatePort(port: Int) {
        require(port in MIN_PORT..MAX_PORT) { "Puerto fuera de rango ($MIN_PORT-$MAX_PORT)" }
        context.serverSettingsDataStore.edit { it[Keys.PORT] = port }
    }

    suspend fun updateBindMode(mode: BindMode) {
        context.serverSettingsDataStore.edit { it[Keys.BIND_MODE] = mode.name }
    }

    suspend fun updateDirectoryListing(enabled: Boolean) {
        context.serverSettingsDataStore.edit { it[Keys.DIRECTORY_LISTING] = enabled }
    }

    suspend fun updateSpaFallback(enabled: Boolean) {
        context.serverSettingsDataStore.edit { it[Keys.SPA_FALLBACK] = enabled }
    }

    suspend fun updateCorsEnabled(enabled: Boolean) {
        context.serverSettingsDataStore.edit { it[Keys.CORS_ENABLED] = enabled }
    }

    suspend fun updateCacheEnabled(enabled: Boolean) {
        context.serverSettingsDataStore.edit { it[Keys.CACHE_ENABLED] = enabled }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.serverSettingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    companion object {
        const val MIN_PORT = 1024
        const val MAX_PORT = 65535
    }
}
