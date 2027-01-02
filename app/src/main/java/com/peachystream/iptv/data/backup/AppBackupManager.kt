package com.peachystream.iptv.data.backup

import android.content.Context
import com.peachystream.iptv.BuildConfig
import com.peachystream.iptv.data.local.AppPreferences
import com.peachystream.iptv.data.local.HiddenCategoryEntity
import com.peachystream.iptv.data.local.LiveSortOrder
import com.peachystream.iptv.data.local.PeachyDatabase
import com.peachystream.iptv.data.local.PlayerSettings
import com.peachystream.iptv.data.local.PlaylistProfileEntity
import com.peachystream.iptv.data.local.SportsChannelPinEntity
import com.peachystream.iptv.data.local.SportsHubPreferences
import com.peachystream.iptv.data.local.StartupDestinationKeys
import com.peachystream.iptv.data.local.VodSortOrder
import com.peachystream.iptv.data.local.VodUserStateEntity
import com.peachystream.iptv.data.sync.BackgroundSyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class BackupPlayerSettings(
    val autoPipEnabled: Boolean = false,
    val preferredResizeMode: Int = 0,
    val preferHardwareDecoder: Boolean = true,
    val defaultUserAgent: String = "PeachyStream/1.0 (Android; IPTV)",
    val themeId: String = "PEACH_GLOW",
    val tmdbApiKey: String = "",
    val autoSyncPlaylistEnabled: Boolean = false,
    val autoSyncPlaylistIntervalHours: Int = 24,
    val autoSyncEpgEnabled: Boolean = false,
    val autoSyncEpgIntervalHours: Int = 12,
    val liveViewMode: String = "CARDS",
    val showChannelNumbers: Boolean = true,
    val skipDbEnabled: Boolean = true,
    val autoSkipSegments: Boolean = false,
    val autoPlayNextEpisode: Boolean = true,
    val liveSortOrder: String = LiveSortOrder.CHANNEL_NUMBER.key,
    val moviesSortOrder: String = VodSortOrder.NAME_ASC.key,
    val showsSortOrder: String = VodSortOrder.NAME_ASC.key,
    val startupDestination: String = StartupDestinationKeys.HOME
)

@Serializable
data class BackupSportsPreferences(
    val hiddenLeagues: List<String> = emptyList(),
    val favoriteLeagues: List<String> = emptyList(),
    val favoriteTeams: List<String> = emptyList()
)

@Serializable
data class BackupHiddenCategory(
    val scope: String,
    val categoryName: String
)

@Serializable
data class BackupChannelActivity(
    val streamUrl: String,
    val name: String,
    val tvgId: String = "",
    val isFavorite: Boolean = false,
    val favoriteOrder: Int = 0,
    val lastWatchedAt: Long = 0L
)

@Serializable
data class BackupVodState(
    val vodType: String,
    val streamUrl: String,
    val isFavorite: Boolean = false,
    val favoritedAt: Long = 0L,
    val lastWatchedAt: Long = 0L,
    val resumePositionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Serializable
data class BackupEpisodeProgress(
    val streamUrl: String,
    val episodeStreamId: String = "",
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val resumePositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastWatchedAt: Long = 0L
)

@Serializable
data class BackupSportsPin(
    val matchKey: String,
    val channelStreamUrl: String,
    val channelName: String
)

@Serializable
data class BackupProfileBundle(
    val name: String,
    val sourceType: String,
    val m3uUrl: String? = null,
    val localM3uContent: String? = null,
    val xtreamServerUrl: String? = null,
    val xtreamUsername: String? = null,
    val xtreamPassword: String? = null,
    val epgUrl: String? = null,
    val avatarColorHex: String = "#FF8E6E",
    val isActive: Boolean = false,
    val parentalLockEnabled: Boolean = false,
    val parentalPinHash: String? = null,
    val blockedCategoriesCsv: String = "",
    val hiddenCategories: List<BackupHiddenCategory> = emptyList(),
    val channelActivity: List<BackupChannelActivity> = emptyList(),
    val vodStates: List<BackupVodState> = emptyList(),
    val episodeProgress: List<BackupEpisodeProgress> = emptyList(),
    val sportsPins: List<BackupSportsPin> = emptyList()
)

@Serializable
data class PeachyStreamBackup(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val appVersion: String = "",
    val exportedAtMs: Long = 0L,
    val playerSettings: BackupPlayerSettings = BackupPlayerSettings(),
    val sportsPreferences: BackupSportsPreferences = BackupSportsPreferences(),
    val profiles: List<BackupProfileBundle> = emptyList()
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}

@Serializable
data class PendingProfileRestore(
    val channelActivity: List<BackupChannelActivity> = emptyList(),
    val sportsPins: List<BackupSportsPin> = emptyList(),
    val episodeProgress: List<BackupEpisodeProgress> = emptyList()
)

data class BackupImportSummary(
    val profileCount: Int,
    val hiddenCategoryCount: Int,
    val channelActivityCount: Int,
    val vodStateCount: Int,
    val episodeProgressCount: Int,
    val sportsPinCount: Int,
    val activeProfileIdToSync: Long?
)

/**
 * Pure JSON codec for [PeachyStreamBackup] so serialization & validation are unit-testable
 * without Android Context or Room.
 */
object AppBackupCodec {
    val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun encode(backup: PeachyStreamBackup): String = json.encodeToString(backup)

    fun decode(rawJson: String): PeachyStreamBackup {
        val trimmed = rawJson.trim()
        require(trimmed.startsWith("{")) { "Selected file is not a valid PeachyStream backup JSON." }
        val parsed = json.decodeFromString<PeachyStreamBackup>(trimmed)
        require(parsed.formatVersion >= 1) { "Unsupported backup format version: ${parsed.formatVersion}" }
        return parsed
    }

    fun toBackupSettings(s: PlayerSettings): BackupPlayerSettings = BackupPlayerSettings(
        autoPipEnabled = s.autoPipEnabled,
        preferredResizeMode = s.preferredResizeMode,
        preferHardwareDecoder = s.preferHardwareDecoder,
        defaultUserAgent = s.defaultUserAgent,
        themeId = s.themeId,
        tmdbApiKey = s.tmdbApiKey,
        autoSyncPlaylistEnabled = s.autoSyncPlaylistEnabled,
        autoSyncPlaylistIntervalHours = s.autoSyncPlaylistIntervalHours,
        autoSyncEpgEnabled = s.autoSyncEpgEnabled,
        autoSyncEpgIntervalHours = s.autoSyncEpgIntervalHours,
        liveViewMode = s.liveViewMode,
        skipDbEnabled = s.skipDbEnabled,
        autoSkipSegments = s.autoSkipSegments,
        autoPlayNextEpisode = s.autoPlayNextEpisode,
        liveSortOrder = s.liveSortOrder,
        moviesSortOrder = s.moviesSortOrder,
        showsSortOrder = s.showsSortOrder,
        startupDestination = s.startupDestination,
        showChannelNumbers = s.showChannelNumbers
    )

    fun fromBackupSettings(b: BackupPlayerSettings): PlayerSettings = PlayerSettings(
        autoPipEnabled = b.autoPipEnabled,
        preferredResizeMode = b.preferredResizeMode.coerceIn(0, 2),
        preferHardwareDecoder = b.preferHardwareDecoder,
        defaultUserAgent = b.defaultUserAgent.ifBlank { "PeachyStream/1.0 (Android; IPTV)" },
        themeId = b.themeId.ifBlank { "PEACH_GLOW" },
        tmdbApiKey = b.tmdbApiKey.trim(),
        autoSyncPlaylistEnabled = b.autoSyncPlaylistEnabled,
        autoSyncPlaylistIntervalHours = b.autoSyncPlaylistIntervalHours.coerceIn(1, 168),
        autoSyncEpgEnabled = b.autoSyncEpgEnabled,
        autoSyncEpgIntervalHours = b.autoSyncEpgIntervalHours.coerceIn(1, 168),
        liveViewMode = if (b.liveViewMode.equals("GRID", ignoreCase = true)) "GRID" else "CARDS",
        skipDbEnabled = b.skipDbEnabled,
        autoSkipSegments = b.autoSkipSegments,
        autoPlayNextEpisode = b.autoPlayNextEpisode,
        liveSortOrder = LiveSortOrder.fromKey(b.liveSortOrder).key,
        moviesSortOrder = VodSortOrder.fromKey(b.moviesSortOrder).key,
        showsSortOrder = VodSortOrder.fromKey(b.showsSortOrder).key,
        startupDestination = StartupDestinationKeys.normalize(b.startupDestination),
        showChannelNumbers = b.showChannelNumbers
    )
}

/**
 * Exports and imports ALL PeachyStream user data across devices:
 * - App settings, theme, TMDB API key, auto-sync schedules, SkipDB toggles, and per-tab sort orders
 * - Sports Hub hidden/favorite leagues & favorite teams
 * - All playlist profiles (Xtream, M3U URL, local M3U, EPG URL, parental controls)
 * - Hidden categories across Live TV, Movies, and Shows
 * - Live TV favorites & watch history
 * - Movies & Shows favorites, watch history & resume positions
 * - Episode watch history & resume positions
 * - Sports Hub pinned channels (portable by stream URL & channel name)
 */
class AppBackupManager(
    private val context: Context,
    private val database: PeachyDatabase,
    private val preferences: AppPreferences
) {
    private val pendingDir: File
        get() = File(context.filesDir, "pending_backup_restore").apply { mkdirs() }

    private fun pendingFileFor(profileId: Long): File = File(pendingDir, "profile_$profileId.json")

    suspend fun exportFullBackupJson(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val playerSettings = preferences.playerSettings.first()
            val sportsPrefs = preferences.sportsPreferences.first()
            val profiles = database.profileDao().getAllSnapshot()

            val bundles = profiles.map { profile ->
                val hiddenCats = database.hiddenCategoryDao().getAllForProfile(profile.id).map {
                    BackupHiddenCategory(scope = it.scope, categoryName = it.categoryName)
                }

                val channelActivity = database.channelDao().getUserActivitySnapshot(profile.id).map { ch ->
                    BackupChannelActivity(
                        streamUrl = ch.streamUrl,
                        name = ch.name,
                        tvgId = ch.tvgId,
                        isFavorite = ch.isFavorite,
                        lastWatchedAt = ch.lastWatchedAt,
                        favoriteOrder = ch.favoriteOrder
                    )
                }

                // Merge persistent vod_user_state with any live vod_items activity so nothing is missed
                val vodStateMap = linkedMapOf<String, BackupVodState>()
                database.vodUserStateDao().getAllForProfile(profile.id).forEach { st ->
                    val key = "${st.vodType}|${st.streamUrl}"
                    vodStateMap[key] = BackupVodState(
                        vodType = st.vodType,
                        streamUrl = st.streamUrl,
                        isFavorite = st.isFavorite,
                        favoritedAt = st.favoritedAt,
                        lastWatchedAt = st.lastWatchedAt,
                        resumePositionMs = st.resumePositionMs,
                        durationMs = st.durationMs
                    )
                }
                database.vodDao().getUserActivitySnapshot(profile.id).forEach { item ->
                    if (item.streamUrl.isBlank()) return@forEach
                    val key = "${item.vodType}|${item.streamUrl}"
                    val prev = vodStateMap[key]
                    vodStateMap[key] = BackupVodState(
                        vodType = item.vodType,
                        streamUrl = item.streamUrl,
                        isFavorite = item.isFavorite || (prev?.isFavorite == true),
                        favoritedAt = maxOf(item.favoritedAt, prev?.favoritedAt ?: 0L),
                        lastWatchedAt = maxOf(item.lastWatchedAt, prev?.lastWatchedAt ?: 0L),
                        resumePositionMs = if (item.lastWatchedAt >= (prev?.lastWatchedAt ?: 0L)) {
                            item.resumePositionMs
                        } else {
                            prev?.resumePositionMs ?: item.resumePositionMs
                        },
                        durationMs = maxOf(item.durationMs, prev?.durationMs ?: 0L)
                    )
                }

                val episodeProgress = database.episodeDao().getWatchedEpisodesSnapshot(profile.id).map { ep ->
                    BackupEpisodeProgress(
                        streamUrl = ep.streamUrl,
                        episodeStreamId = ep.episodeStreamId,
                        seasonNumber = ep.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        resumePositionMs = ep.resumePositionMs,
                        durationMs = ep.durationMs,
                        lastWatchedAt = ep.lastWatchedAt
                    )
                }

                val sportsPins = database.sportsPinDao().getPinsSnapshot(profile.id).mapNotNull { pin ->
                    val ch = database.channelDao().getChannelById(pin.channelId) ?: return@mapNotNull null
                    BackupSportsPin(
                        matchKey = pin.matchKey,
                        channelStreamUrl = ch.streamUrl,
                        channelName = ch.name
                    )
                }

                BackupProfileBundle(
                    name = profile.name,
                    sourceType = profile.sourceType,
                    m3uUrl = profile.m3uUrl,
                    localM3uContent = profile.localM3uContent,
                    xtreamServerUrl = profile.xtreamServerUrl,
                    xtreamUsername = profile.xtreamUsername,
                    xtreamPassword = profile.xtreamPassword,
                    epgUrl = profile.epgUrl,
                    avatarColorHex = profile.avatarColorHex,
                    isActive = profile.isActive,
                    parentalLockEnabled = profile.parentalLockEnabled,
                    parentalPinHash = profile.parentalPinHash,
                    blockedCategoriesCsv = profile.blockedCategoriesCsv,
                    hiddenCategories = hiddenCats,
                    channelActivity = channelActivity,
                    vodStates = vodStateMap.values.toList(),
                    episodeProgress = episodeProgress,
                    sportsPins = sportsPins
                )
            }

            val backup = PeachyStreamBackup(
                formatVersion = PeachyStreamBackup.CURRENT_FORMAT_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                exportedAtMs = System.currentTimeMillis(),
                playerSettings = AppBackupCodec.toBackupSettings(playerSettings),
                sportsPreferences = BackupSportsPreferences(
                    hiddenLeagues = sportsPrefs.hiddenLeagues.sorted(),
                    favoriteLeagues = sportsPrefs.favoriteLeagues.sorted(),
                    favoriteTeams = sportsPrefs.favoriteTeams.sorted()
                ),
                profiles = bundles
            )
            AppBackupCodec.encode(backup)
        }
    }

    suspend fun importFullBackupJson(rawJson: String): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val backup = AppBackupCodec.decode(rawJson)

            // 1. Restore all app, playback, sort, SkipDB, TMDB, theme & Sports Hub preferences
            val restoredSettings = AppBackupCodec.fromBackupSettings(backup.playerSettings)
            val restoredSports = SportsHubPreferences(
                hiddenLeagues = backup.sportsPreferences.hiddenLeagues.toSet(),
                favoriteLeagues = backup.sportsPreferences.favoriteLeagues.toSet(),
                favoriteTeams = backup.sportsPreferences.favoriteTeams.toSet()
            )
            preferences.applyImportedPreferences(restoredSettings, restoredSports)
            runCatching { BackgroundSyncScheduler.applySettings(context, restoredSettings) }

            // 2. Restore all profiles + per-profile hidden categories, favorites, watch history, pins & episode progress
            val existingProfiles = database.profileDao().getAllSnapshot()
            var targetActiveProfileId: Long? = null
            var activeNeedsSync = false
            var totalHidden = 0
            var totalChannels = 0
            var totalVods = 0
            var totalEpisodes = 0
            var totalPins = 0

            for (bundle in backup.profiles) {
                val matchedExisting = findMatchingProfile(existingProfiles, bundle)
                val profileId = if (matchedExisting != null) {
                    database.profileDao().update(
                        matchedExisting.copy(
                            name = bundle.name,
                            sourceType = bundle.sourceType,
                            m3uUrl = bundle.m3uUrl,
                            localM3uContent = bundle.localM3uContent,
                            xtreamServerUrl = bundle.xtreamServerUrl,
                            xtreamUsername = bundle.xtreamUsername,
                            xtreamPassword = bundle.xtreamPassword,
                            epgUrl = bundle.epgUrl,
                            avatarColorHex = bundle.avatarColorHex,
                            parentalLockEnabled = bundle.parentalLockEnabled,
                            parentalPinHash = bundle.parentalPinHash,
                            blockedCategoriesCsv = bundle.blockedCategoriesCsv
                        )
                    )
                    matchedExisting.id
                } else {
                    database.profileDao().insert(
                        PlaylistProfileEntity(
                            name = bundle.name,
                            sourceType = bundle.sourceType,
                            m3uUrl = bundle.m3uUrl,
                            localM3uContent = bundle.localM3uContent,
                            xtreamServerUrl = bundle.xtreamServerUrl,
                            xtreamUsername = bundle.xtreamUsername,
                            xtreamPassword = bundle.xtreamPassword,
                            epgUrl = bundle.epgUrl,
                            avatarColorHex = bundle.avatarColorHex,
                            isActive = false,
                            parentalLockEnabled = bundle.parentalLockEnabled,
                            parentalPinHash = bundle.parentalPinHash,
                            blockedCategoriesCsv = bundle.blockedCategoriesCsv
                        )
                    )
                }

                if (bundle.isActive || targetActiveProfileId == null) {
                    targetActiveProfileId = profileId
                    activeNeedsSync = (matchedExisting == null || matchedExisting.channelCount == 0)
                }

                // Restore hidden categories
                database.hiddenCategoryDao().deleteForProfile(profileId)
                if (bundle.hiddenCategories.isNotEmpty()) {
                    database.hiddenCategoryDao().insertAll(
                        bundle.hiddenCategories.map {
                            HiddenCategoryEntity(
                                profileId = profileId,
                                scope = it.scope,
                                categoryName = it.categoryName
                            )
                        }
                    )
                    totalHidden += bundle.hiddenCategories.size
                }

                // Restore persistent VOD user state (automatically survives & re-attaches on future syncs too!)
                if (bundle.vodStates.isNotEmpty()) {
                    val entities = bundle.vodStates.filter { it.streamUrl.isNotBlank() }.map { st ->
                        VodUserStateEntity(
                            profileId = profileId,
                            vodType = st.vodType,
                            streamUrl = st.streamUrl,
                            isFavorite = st.isFavorite,
                            favoritedAt = st.favoritedAt,
                            lastWatchedAt = st.lastWatchedAt,
                            resumePositionMs = st.resumePositionMs,
                            durationMs = st.durationMs
                        )
                    }
                    database.vodUserStateDao().upsertAll(entities)
                    entities.forEach { st ->
                        database.vodDao().restoreUserActivityByStreamUrl(
                            profileId = profileId,
                            streamUrl = st.streamUrl,
                            isFavorite = st.isFavorite,
                            lastWatchedAt = st.lastWatchedAt,
                            resumePositionMs = st.resumePositionMs,
                            durationMs = st.durationMs,
                            favoritedAt = st.favoritedAt
                        )
                    }
                    totalVods += entities.size
                }

                // Persist pending restore bundle for channels, sports pins & episodes (for brand-new unsynced devices!)
                val pending = PendingProfileRestore(
                    channelActivity = bundle.channelActivity,
                    sportsPins = bundle.sportsPins,
                    episodeProgress = bundle.episodeProgress
                )
                savePendingRestore(profileId, pending)

                // Immediately apply to any channels/episodes already present on this device
                applyPendingChannelAndPinRestore(profileId)
                applyPendingEpisodeRestore(profileId)

                totalChannels += bundle.channelActivity.size
                totalEpisodes += bundle.episodeProgress.size
                totalPins += bundle.sportsPins.size
            }

            if (targetActiveProfileId != null) {
                database.profileDao().setActiveProfile(targetActiveProfileId)
            }

            BackupImportSummary(
                profileCount = backup.profiles.size,
                hiddenCategoryCount = totalHidden,
                channelActivityCount = totalChannels,
                vodStateCount = totalVods,
                episodeProgressCount = totalEpisodes,
                sportsPinCount = totalPins,
                activeProfileIdToSync = if (activeNeedsSync) targetActiveProfileId else null
            )
        }
    }

    /**
     * Re-attaches any imported channel favorites, watch history, and sports pins once a newly
     * imported profile finishes syncing its channels on a new device.
     */
    suspend fun applyPendingChannelAndPinRestore(profileId: Long) = withContext(Dispatchers.IO) {
        val pending = loadPendingRestore(profileId) ?: return@withContext
        if (pending.channelActivity.isEmpty() && pending.sportsPins.isEmpty()) return@withContext

        var appliedAnyChannel = false
        for (act in pending.channelActivity) {
            val updated = if (act.streamUrl.isNotBlank()) {
                database.channelDao().restoreUserActivityByStreamUrl(
                    profileId = profileId,
                    streamUrl = act.streamUrl,
                    isFavorite = act.isFavorite,
                    lastWatchedAt = act.lastWatchedAt,
                    favoriteOrder = act.favoriteOrder
                )
            } else {
                0
            }
            if (updated > 0) {
                appliedAnyChannel = true
            } else if (act.name.isNotBlank()) {
                val byName = database.channelDao().restoreUserActivityByName(
                    profileId = profileId,
                    name = act.name,
                    isFavorite = act.isFavorite,
                    lastWatchedAt = act.lastWatchedAt,
                    favoriteOrder = act.favoriteOrder
                )
                if (byName > 0) appliedAnyChannel = true
            }
        }

        var appliedAnyPin = false
        for (pin in pending.sportsPins) {
            val ch = pin.channelStreamUrl.takeIf { it.isNotBlank() }
                ?.let { database.channelDao().getByStreamUrl(profileId, it) }
                ?: pin.channelName.takeIf { it.isNotBlank() }
                    ?.let { database.channelDao().getByName(profileId, it) }
            if (ch != null) {
                database.sportsPinDao().upsertPin(
                    SportsChannelPinEntity(
                        profileId = profileId,
                        matchKey = pin.matchKey,
                        channelId = ch.id
                    )
                )
                appliedAnyPin = true
            }
        }

        // Once channels are synced and applied, clear channelActivity & sportsPins from pending file
        // while keeping episodeProgress until episodes are loaded lazily!
        if (appliedAnyChannel || appliedAnyPin) {
            val remaining = pending.copy(channelActivity = emptyList(), sportsPins = emptyList())
            if (remaining.episodeProgress.isEmpty()) {
                pendingFileFor(profileId).delete()
            } else {
                savePendingRestore(profileId, remaining)
            }
        }
    }

    /**
     * Re-attaches any imported episode watch history & resume positions when a series' episodes
     * are loaded on a new device.
     */
    suspend fun applyPendingEpisodeRestore(profileId: Long) = withContext(Dispatchers.IO) {
        val pending = loadPendingRestore(profileId) ?: return@withContext
        if (pending.episodeProgress.isEmpty()) return@withContext

        val stillUnmatched = mutableListOf<BackupEpisodeProgress>()
        for (ep in pending.episodeProgress) {
            val updated = if (ep.streamUrl.isNotBlank()) {
                database.episodeDao().restoreProgressByStreamUrl(
                    profileId = profileId,
                    streamUrl = ep.streamUrl,
                    positionMs = ep.resumePositionMs,
                    durationMs = ep.durationMs,
                    timestampMs = ep.lastWatchedAt
                )
            } else {
                0
            }
            if (updated <= 0) {
                stillUnmatched.add(ep)
            }
        }

        val remaining = pending.copy(episodeProgress = stillUnmatched)
        if (remaining.channelActivity.isEmpty() && remaining.sportsPins.isEmpty() && remaining.episodeProgress.isEmpty()) {
            pendingFileFor(profileId).delete()
        } else {
            savePendingRestore(profileId, remaining)
        }
    }

    private fun savePendingRestore(profileId: Long, pending: PendingProfileRestore) {
        runCatching {
            pendingFileFor(profileId).writeText(AppBackupCodec.json.encodeToString(pending))
        }
    }

    private fun loadPendingRestore(profileId: Long): PendingProfileRestore? {
        val file = pendingFileFor(profileId)
        if (!file.exists()) return null
        return runCatching {
            AppBackupCodec.json.decodeFromString<PendingProfileRestore>(file.readText())
        }.getOrNull()
    }

    private fun findMatchingProfile(
        existing: List<PlaylistProfileEntity>,
        bundle: BackupProfileBundle
    ): PlaylistProfileEntity? {
        return existing.firstOrNull { cur ->
            when {
                !bundle.xtreamServerUrl.isNullOrBlank() && !bundle.xtreamUsername.isNullOrBlank() ->
                    cur.xtreamServerUrl.equals(bundle.xtreamServerUrl, ignoreCase = true) &&
                        cur.xtreamUsername.equals(bundle.xtreamUsername, ignoreCase = true)
                !bundle.m3uUrl.isNullOrBlank() ->
                    cur.m3uUrl.equals(bundle.m3uUrl, ignoreCase = true)
                else -> cur.name.equals(bundle.name, ignoreCase = true) && cur.sourceType == bundle.sourceType
            }
        }
    }
}
