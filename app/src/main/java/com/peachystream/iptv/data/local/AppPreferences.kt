package com.peachystream.iptv.data.local

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.peachystream.iptv.player.LivePreviewPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

fun isAndroidTv(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTvMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    return isTvMode || hasLeanback
}

private val Context.settingsDataStore by preferencesDataStore(name = "peachystream_settings")

object StartupDestinationKeys {
    const val HOME = "HOME"
    const val LIVE_TV = "LIVE_TV"
    const val SPORTS = "SPORTS"
    const val MOVIES = "MOVIES"
    const val SHOWS = "SHOWS"
    const val SETTINGS = "SETTINGS"
    val ALLOWED: Set<String> = setOf(HOME, LIVE_TV, SPORTS, MOVIES, SHOWS, SETTINGS)

    fun normalize(raw: String?): String {
        val candidate = raw?.trim()?.uppercase()
        return if (candidate != null && candidate in ALLOWED) candidate else HOME
    }
}

data class PlayerSettings(
    val autoPipEnabled: Boolean = false,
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
    val showChannelNumbers: Boolean = true,
    val skipDbEnabled: Boolean = true,
    val autoSkipSegments: Boolean = false,
    val autoPlayNextEpisode: Boolean = true,
    val liveSortOrder: String = LiveSortOrder.CHANNEL_NUMBER.key,
    val moviesSortOrder: String = VodSortOrder.NAME_ASC.key,
    val showsSortOrder: String = VodSortOrder.NAME_ASC.key,
    val startupDestination: String = StartupDestinationKeys.HOME
)

data class SportsHubPreferences(
    val hiddenLeagues: Set<String> = emptySet(),
    val favoriteLeagues: Set<String> = emptySet(),
    val favoriteTeams: Set<String> = emptySet()
)

data class SimklPreferences(
    val accessToken: String = "",
    val refreshToken: String = "",
    val tokenExpiresAtMs: Long = 0L,
    val username: String = "",
    val accountType: String = "",
    val scrobbleEnabled: Boolean = true,
    val activitiesSnapshotJson: String = "",
    val lastSyncAtMs: Long = 0L
) {
    val isConnected: Boolean
        get() = accessToken.isNotBlank() || refreshToken.isNotBlank()
}

class AppPreferences(private val context: Context) {

    val defaultLiveViewMode: String = LivePreviewPolicy.defaultLiveViewMode(isAndroidTv(context))

    private object Keys {
        val AUTO_PIP = booleanPreferencesKey("auto_pip_on_home_enabled")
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
        val SHOW_CHANNEL_NUMBERS = booleanPreferencesKey("show_channel_numbers")
        val SKIP_DB_ENABLED = booleanPreferencesKey("skip_db_enabled")
        val AUTO_SKIP_SEGMENTS = booleanPreferencesKey("auto_skip_segments")
        val AUTO_PLAY_NEXT_EPISODE = booleanPreferencesKey("auto_play_next_episode")
        val LIVE_SORT_ORDER = stringPreferencesKey("live_sort_order")
        val MOVIES_SORT_ORDER = stringPreferencesKey("movies_sort_order")
        val SHOWS_SORT_ORDER = stringPreferencesKey("shows_sort_order")
        val STARTUP_DESTINATION = stringPreferencesKey("startup_destination")
        val SPORTS_HIDDEN_LEAGUES = stringSetPreferencesKey("sports_hidden_leagues")
        val SPORTS_FAVORITE_LEAGUES = stringSetPreferencesKey("sports_favorite_leagues")
        val SPORTS_FAVORITE_TEAMS = stringSetPreferencesKey("sports_favorite_teams")

        // Simkl AUTH V2 device-local session (kept separate from cross-device JSON backups)
        val SIMKL_ACCESS_TOKEN = stringPreferencesKey("simkl_access_token")
        val SIMKL_REFRESH_TOKEN = stringPreferencesKey("simkl_refresh_token")
        val SIMKL_TOKEN_EXPIRES_AT_MS = longPreferencesKey("simkl_token_expires_at_ms")
        val SIMKL_USERNAME = stringPreferencesKey("simkl_username")
        val SIMKL_ACCOUNT_TYPE = stringPreferencesKey("simkl_account_type")
        val SIMKL_SCROBBLE_ENABLED = booleanPreferencesKey("simkl_scrobble_enabled")
        val SIMKL_ACTIVITIES_SNAPSHOT = stringPreferencesKey("simkl_activities_snapshot")
        val SIMKL_LAST_SYNC_AT_MS = longPreferencesKey("simkl_last_sync_at_ms")
    }

    val playerSettings: Flow<PlayerSettings> = context.settingsDataStore.data.map { prefs ->
        PlayerSettings(
            autoPipEnabled = prefs[Keys.AUTO_PIP] ?: false,
            preferredResizeMode = prefs[Keys.RESIZE_MODE] ?: 0,
            preferHardwareDecoder = prefs[Keys.HARDWARE_DECODER] ?: true,
            defaultUserAgent = prefs[Keys.USER_AGENT] ?: "PeachyStream/1.0 (Android; IPTV)",
            themeId = prefs[Keys.THEME_ID] ?: "PEACH_GLOW",
            tmdbApiKey = prefs[Keys.TMDB_API_KEY] ?: "",
            autoSyncPlaylistEnabled = prefs[Keys.AUTO_SYNC_PLAYLIST_ENABLED] ?: false,
            autoSyncPlaylistIntervalHours = (prefs[Keys.AUTO_SYNC_PLAYLIST_HOURS] ?: 24).coerceAtLeast(1),
            autoSyncEpgEnabled = prefs[Keys.AUTO_SYNC_EPG_ENABLED] ?: false,
            autoSyncEpgIntervalHours = (prefs[Keys.AUTO_SYNC_EPG_HOURS] ?: 12).coerceAtLeast(1),
            liveViewMode = prefs[Keys.LIVE_VIEW_MODE] ?: defaultLiveViewMode,
            showChannelNumbers = prefs[Keys.SHOW_CHANNEL_NUMBERS] ?: true,
            skipDbEnabled = prefs[Keys.SKIP_DB_ENABLED] ?: true,
            autoSkipSegments = prefs[Keys.AUTO_SKIP_SEGMENTS] ?: false,
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT_EPISODE] ?: true,
            liveSortOrder = LiveSortOrder.fromKey(prefs[Keys.LIVE_SORT_ORDER]).key,
            moviesSortOrder = VodSortOrder.fromKey(prefs[Keys.MOVIES_SORT_ORDER]).key,
            showsSortOrder = VodSortOrder.fromKey(prefs[Keys.SHOWS_SORT_ORDER]).key,
            startupDestination = StartupDestinationKeys.normalize(prefs[Keys.STARTUP_DESTINATION])
        )
    }

    val sportsPreferences: Flow<SportsHubPreferences> = context.settingsDataStore.data.map { prefs ->
        SportsHubPreferences(
            hiddenLeagues = prefs[Keys.SPORTS_HIDDEN_LEAGUES] ?: emptySet(),
            favoriteLeagues = prefs[Keys.SPORTS_FAVORITE_LEAGUES] ?: emptySet(),
            favoriteTeams = prefs[Keys.SPORTS_FAVORITE_TEAMS] ?: emptySet()
        )
    }

    val simklPreferences: Flow<SimklPreferences> = context.settingsDataStore.data.map { prefs ->
        SimklPreferences(
            accessToken = prefs[Keys.SIMKL_ACCESS_TOKEN] ?: "",
            refreshToken = prefs[Keys.SIMKL_REFRESH_TOKEN] ?: "",
            tokenExpiresAtMs = prefs[Keys.SIMKL_TOKEN_EXPIRES_AT_MS] ?: 0L,
            username = prefs[Keys.SIMKL_USERNAME] ?: "",
            accountType = prefs[Keys.SIMKL_ACCOUNT_TYPE] ?: "",
            scrobbleEnabled = prefs[Keys.SIMKL_SCROBBLE_ENABLED] ?: true,
            activitiesSnapshotJson = prefs[Keys.SIMKL_ACTIVITIES_SNAPSHOT] ?: "",
            lastSyncAtMs = prefs[Keys.SIMKL_LAST_SYNC_AT_MS] ?: 0L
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

    suspend fun setShowChannelNumbers(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_CHANNEL_NUMBERS] = show }
    }

    suspend fun setSkipDbEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SKIP_DB_ENABLED] = enabled }
    }

    suspend fun setAutoSkipSegments(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SKIP_SEGMENTS] = enabled }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_PLAY_NEXT_EPISODE] = enabled }
    }

    suspend fun setLiveSortOrder(order: LiveSortOrder) {
        context.settingsDataStore.edit { it[Keys.LIVE_SORT_ORDER] = order.key }
    }

    suspend fun setMoviesSortOrder(order: VodSortOrder) {
        context.settingsDataStore.edit { it[Keys.MOVIES_SORT_ORDER] = order.key }
    }

    suspend fun setShowsSortOrder(order: VodSortOrder) {
        context.settingsDataStore.edit { it[Keys.SHOWS_SORT_ORDER] = order.key }
    }

    suspend fun setStartupDestination(destinationKey: String) {
        context.settingsDataStore.edit {
            it[Keys.STARTUP_DESTINATION] = StartupDestinationKeys.normalize(destinationKey)
        }
    }

    suspend fun applyImportedPreferences(
        settings: PlayerSettings,
        sports: SportsHubPreferences
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_PIP] = settings.autoPipEnabled
            prefs[Keys.RESIZE_MODE] = settings.preferredResizeMode.coerceIn(0, 2)
            prefs[Keys.HARDWARE_DECODER] = settings.preferHardwareDecoder
            prefs[Keys.USER_AGENT] = settings.defaultUserAgent.ifBlank { "PeachyStream/1.0 (Android; IPTV)" }
            prefs[Keys.THEME_ID] = settings.themeId.ifBlank { "PEACH_GLOW" }
            prefs[Keys.TMDB_API_KEY] = settings.tmdbApiKey.trim()
            prefs[Keys.AUTO_SYNC_PLAYLIST_ENABLED] = settings.autoSyncPlaylistEnabled
            prefs[Keys.AUTO_SYNC_PLAYLIST_HOURS] = settings.autoSyncPlaylistIntervalHours.coerceIn(1, 168)
            prefs[Keys.AUTO_SYNC_EPG_ENABLED] = settings.autoSyncEpgEnabled
            prefs[Keys.AUTO_SYNC_EPG_HOURS] = settings.autoSyncEpgIntervalHours.coerceIn(1, 168)
            prefs[Keys.LIVE_VIEW_MODE] = if (settings.liveViewMode.equals("GRID", ignoreCase = true)) "GRID" else "CARDS"
            prefs[Keys.SHOW_CHANNEL_NUMBERS] = settings.showChannelNumbers
            prefs[Keys.SKIP_DB_ENABLED] = settings.skipDbEnabled
            prefs[Keys.AUTO_SKIP_SEGMENTS] = settings.autoSkipSegments
            prefs[Keys.AUTO_PLAY_NEXT_EPISODE] = settings.autoPlayNextEpisode
            prefs[Keys.LIVE_SORT_ORDER] = LiveSortOrder.fromKey(settings.liveSortOrder).key
            prefs[Keys.MOVIES_SORT_ORDER] = VodSortOrder.fromKey(settings.moviesSortOrder).key
            prefs[Keys.SHOWS_SORT_ORDER] = VodSortOrder.fromKey(settings.showsSortOrder).key
            prefs[Keys.STARTUP_DESTINATION] = StartupDestinationKeys.normalize(settings.startupDestination)
            prefs[Keys.SPORTS_HIDDEN_LEAGUES] = sports.hiddenLeagues
            prefs[Keys.SPORTS_FAVORITE_LEAGUES] = sports.favoriteLeagues
            prefs[Keys.SPORTS_FAVORITE_TEAMS] = sports.favoriteTeams
        }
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

    suspend fun saveSimklAuth(
        accessToken: String,
        refreshToken: String,
        tokenExpiresAtMs: Long
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SIMKL_ACCESS_TOKEN] = accessToken.trim()
            if (refreshToken.isNotBlank()) {
                prefs[Keys.SIMKL_REFRESH_TOKEN] = refreshToken.trim()
            }
            prefs[Keys.SIMKL_TOKEN_EXPIRES_AT_MS] = tokenExpiresAtMs
        }
    }

    suspend fun setSimklUserProfile(username: String, accountType: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SIMKL_USERNAME] = username.trim()
            prefs[Keys.SIMKL_ACCOUNT_TYPE] = accountType.trim()
        }
    }

    suspend fun setSimklScrobbleEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SIMKL_SCROBBLE_ENABLED] = enabled
        }
    }

    suspend fun setSimklSyncState(activitiesSnapshotJson: String, lastSyncAtMs: Long) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SIMKL_ACTIVITIES_SNAPSHOT] = activitiesSnapshotJson
            prefs[Keys.SIMKL_LAST_SYNC_AT_MS] = lastSyncAtMs
        }
    }

    suspend fun clearSimklSession() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.SIMKL_ACCESS_TOKEN)
            prefs.remove(Keys.SIMKL_REFRESH_TOKEN)
            prefs.remove(Keys.SIMKL_TOKEN_EXPIRES_AT_MS)
            prefs.remove(Keys.SIMKL_USERNAME)
            prefs.remove(Keys.SIMKL_ACCOUNT_TYPE)
            prefs.remove(Keys.SIMKL_ACTIVITIES_SNAPSHOT)
            prefs.remove(Keys.SIMKL_LAST_SYNC_AT_MS)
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
