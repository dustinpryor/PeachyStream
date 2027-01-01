package com.peachystream.iptv.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.settingsDataStore by preferencesDataStore(name = "peachystream_settings")

data class PlayerSettings(
    val autoPipEnabled: Boolean = true,
    val preferredResizeMode: Int = 0, // 0=FIT, 1=FILL, 2=ZOOM
    val preferHardwareDecoder: Boolean = true,
    val defaultUserAgent: String = "PeachyStream/1.0 (Android; IPTV)",
    val themeId: String = "PEACH_GLOW",
    val tmdbApiKey: String = "",
    val autoSyncPlaylistEnabled: Boolean = false,
    val autoSyncPlaylistIntervalHours: Int = 24,
    val autoSyncEpgEnabled: Boolean = false,
    val autoSyncEpgIntervalHours: Int = 12,
    val liveViewMode: String = "CARDS", // "CARDS" or "GRID"
    val skipDbEnabled: Boolean = true,
    val autoSkipSegments: Boolean = false
)

data class SportsHubPreferences(
    val hiddenLeagues: Set<String> = emptySet(),
    val favoriteLeagues: Set<String> = emptySet(),
    val favoriteTeams: Set<String> = emptySet()
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val AUTO_PIP = booleanPreferencesKey("auto_pip_enabled")
        val RESIZE_MODE = intPreferencesKey("preferred_resize_mode")
        val HARDWARE_DECODER = booleanPreferencesKey("prefer_hardware_decoder")
        val USER_AGENT = stringPreferencesKey("default_user_agent")
        val THEME_ID = stringPreferencesKey("app_theme_id")
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        val AUTO_SYNC_PLAYLIST_ENABLED = booleanPreferencesKey("auto_sync_playlist_enabled")
        val AUTO_SYNC_PLAYLIST_HOURS = intPreferencesKey("auto_sync_playlist_hours")
        val AUTO_SYNC_EPG_ENABLED = booleanPreferencesKey("auto_sync_epg_enabled")
        val AUTO_SYNC_EPG_HOURS = intPreferencesKey("auto_sync_epg_hours")
        val LIVE_VIEW_MODE = stringPreferencesKey("live_view_mode")
        val SKIP_DB_ENABLED = booleanPreferencesKey("skip_db_enabled")
        val AUTO_SKIP_SEGMENTS = booleanPreferencesKey("auto_skip_segments")
        val SPORTS_HIDDEN_LEAGUES = stringSetPreferencesKey("sports_hidden_leagues")
        val SPORTS_FAVORITE_LEAGUES = stringSetPreferencesKey("sports_favorite_leagues")
        val SPORTS_FAVORITE_TEAMS = stringSetPreferencesKey("sports_favorite_teams")
    }

    val playerSettings: Flow<PlayerSettings> = context.settingsDataStore.data.map { prefs ->
        PlayerSettings(
            autoPipEnabled = prefs[Keys.AUTO_PIP] ?: true,
            preferredResizeMode = prefs[Keys.RESIZE_MODE] ?: 0,
            preferHardwareDecoder = prefs[Keys.HARDWARE_DECODER] ?: true,
            defaultUserAgent = prefs[Keys.USER_AGENT] ?: "PeachyStream/1.0 (Android; IPTV)",
            themeId = prefs[Keys.THEME_ID] ?: "PEACH_GLOW",
            tmdbApiKey = prefs[Keys.TMDB_API_KEY] ?: "",
            autoSyncPlaylistEnabled = prefs[Keys.AUTO_SYNC_PLAYLIST_ENABLED] ?: false,
            autoSyncPlaylistIntervalHours = (prefs[Keys.AUTO_SYNC_PLAYLIST_HOURS] ?: 24).coerceAtLeast(1),
            autoSyncEpgEnabled = prefs[Keys.AUTO_SYNC_EPG_ENABLED] ?: false,
            autoSyncEpgIntervalHours = (prefs[Keys.AUTO_SYNC_EPG_HOURS] ?: 12).coerceAtLeast(1),
            liveViewMode = prefs[Keys.LIVE_VIEW_MODE] ?: "CARDS",
            skipDbEnabled = prefs[Keys.SKIP_DB_ENABLED] ?: true,
            autoSkipSegments = prefs[Keys.AUTO_SKIP_SEGMENTS] ?: false
        )
    }

    val sportsPreferences: Flow<SportsHubPreferences> = context.settingsDataStore.data.map { prefs ->
        SportsHubPreferences(
            hiddenLeagues = prefs[Keys.SPORTS_HIDDEN_LEAGUES] ?: emptySet(),
            favoriteLeagues = prefs[Keys.SPORTS_FAVORITE_LEAGUES] ?: emptySet(),
            favoriteTeams = prefs[Keys.SPORTS_FAVORITE_TEAMS] ?: emptySet()
        )
    }

    suspend fun setAutoPip(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_PIP] = enabled }
    }

    suspend fun setResizeMode(mode: Int) {
        context.settingsDataStore.edit { it[Keys.RESIZE_MODE] = mode }
    }

    suspend fun setHardwareDecoder(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HARDWARE_DECODER] = enabled }
    }

    suspend fun setUserAgent(userAgent: String) {
        context.settingsDataStore.edit { it[Keys.USER_AGENT] = userAgent }
    }

    suspend fun setThemeId(themeId: String) {
        context.settingsDataStore.edit { it[Keys.THEME_ID] = themeId }
    }

    suspend fun setTmdbApiKey(apiKey: String) {
        context.settingsDataStore.edit { it[Keys.TMDB_API_KEY] = apiKey.trim() }
    }

    suspend fun setAutoSyncPlaylist(enabled: Boolean, intervalHours: Int) {
        context.settingsDataStore.edit {
            it[Keys.AUTO_SYNC_PLAYLIST_ENABLED] = enabled
            it[Keys.AUTO_SYNC_PLAYLIST_HOURS] = intervalHours.coerceIn(1, 168)
        }
    }

    suspend fun setAutoSyncEpg(enabled: Boolean, intervalHours: Int) {
        context.settingsDataStore.edit {
            it[Keys.AUTO_SYNC_EPG_ENABLED] = enabled
            it[Keys.AUTO_SYNC_EPG_HOURS] = intervalHours.coerceIn(1, 168)
        }
    }

    suspend fun setLiveViewMode(mode: String) {
        val normalized = if (mode.equals("GRID", ignoreCase = true)) "GRID" else "CARDS"
        context.settingsDataStore.edit { it[Keys.LIVE_VIEW_MODE] = normalized }
    }

    suspend fun setSkipDbEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SKIP_DB_ENABLED] = enabled }
    }

    suspend fun setAutoSkipSegments(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SKIP_SEGMENTS] = enabled }
    }

    suspend fun setLeagueHidden(leagueName: String, hidden: Boolean) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.SPORTS_HIDDEN_LEAGUES]?.toMutableSet() ?: mutableSetOf()
            if (hidden) {
                current.add(leagueName)
                // Also remove from favorites if hidden
                val favs = prefs[Keys.SPORTS_FAVORITE_LEAGUES]?.toMutableSet() ?: mutableSetOf()
                favs.remove(leagueName)
                prefs[Keys.SPORTS_FAVORITE_LEAGUES] = favs
            } else {
                current.remove(leagueName)
            }
            prefs[Keys.SPORTS_HIDDEN_LEAGUES] = current
        }
    }

    suspend fun clearHiddenLeagues() {
        context.settingsDataStore.edit { it[Keys.SPORTS_HIDDEN_LEAGUES] = emptySet() }
    }

    suspend fun setLeagueFavorite(leagueName: String, favorite: Boolean) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.SPORTS_FAVORITE_LEAGUES]?.toMutableSet() ?: mutableSetOf()
            if (favorite) {
                current.add(leagueName)
                // Unhide league automatically if favorited
                val hidden = prefs[Keys.SPORTS_HIDDEN_LEAGUES]?.toMutableSet() ?: mutableSetOf()
                hidden.remove(leagueName)
                prefs[Keys.SPORTS_HIDDEN_LEAGUES] = hidden
            } else {
                current.remove(leagueName)
            }
            prefs[Keys.SPORTS_FAVORITE_LEAGUES] = current
        }
    }

    suspend fun toggleFavoriteTeam(teamName: String) {
        val cleaned = teamName.trim()
        if (cleaned.isBlank()) return
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.SPORTS_FAVORITE_TEAMS]?.toMutableSet() ?: mutableSetOf()
            val existing = current.firstOrNull { it.equals(cleaned, ignoreCase = true) }
            if (existing != null) {
                current.remove(existing)
            } else {
                current.add(cleaned)
            }
            prefs[Keys.SPORTS_FAVORITE_TEAMS] = current
        }
    }
}

object ParentalPinHelper {
    private const val SALT = "PeachyStream::PIN::v1::"

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest((SALT + pin.trim()).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        return hashPin(pin) == storedHash
    }
}
