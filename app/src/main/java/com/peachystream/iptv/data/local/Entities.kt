package com.peachystream.iptv.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PlaylistSourceType {
    M3U_URL,
    M3U_LOCAL,
    XTREAM
}

enum class VodType {
    MOVIE,
    SERIES
}

@Entity(tableName = "playlist_profiles")
data class PlaylistProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceType: String, // PlaylistSourceType.name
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
    val lastSyncedAt: Long = 0L,
    val channelCount: Int = 0,
    val vodCount: Int = 0,
    val expiryTimestamp: Long? = null
)

@Entity(
    tableName = "channels",
    indices = [
        Index(value = ["profileId"]),
        Index(value = ["profileId", "groupTitle"]),
        Index(value = ["profileId", "tvgId"]),
        Index(value = ["profileId", "normalizedName"]),
        Index(value = ["profileId", "isAdult", "channelNumber"]),
        Index(value = ["profileId", "lastWatchedAt"]),
        Index(value = ["profileId", "catchupDays"])
    ]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val streamId: String = "",
    val name: String,
    val normalizedName: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val groupTitle: String = "Uncategorized",
    val tvgId: String = "",
    val tvgName: String = "",
    val channelNumber: Int = 0,
    val userAgent: String? = null,
    val referrer: String? = null,
    val isFavorite: Boolean = false,
    val favoriteOrder: Int = 0,
    val isAdult: Boolean = false,
    val catchupDays: Int = 0,
    val catchupType: String = "",
    val catchupSource: String = "",
    val lastWatchedAt: Long = 0L
)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["profileId", "channelTvgId", "startTimeMs"]),
        Index(value = ["profileId", "endTimeMs"])
    ]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val channelTvgId: String,
    val channelDisplayName: String = "",
    val title: String,
    val description: String = "",
    val category: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long,
    val iconUrl: String? = null
)

@Entity(
    tableName = "vod_items",
    indices = [
        Index(value = ["profileId", "vodType"]),
        Index(value = ["profileId", "categoryName"]),
        Index(value = ["profileId", "lastWatchedAt"]),
        Index(value = ["profileId", "vodType", "isAdult", "name"]),
        Index(value = ["profileId", "vodType", "favoritedAt"]),
        Index(value = ["profileId", "vodType", "categoryName"]),
        Index(value = ["profileId", "vodType", "isFavorite", "favoritedAt"]),
        Index(value = ["profileId", "streamUrl"])
    ]
)
data class VodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val vodType: String, // VodType.name
    val streamId: String = "",
    val name: String,
    val categoryName: String = "General",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val plot: String = "",
    val genre: String = "",
    val releaseYear: String = "",
    val rating: String = "",
    val streamUrl: String = "",
    val containerExtension: String = "mp4",
    val isFavorite: Boolean = false,
    val favoritedAt: Long = 0L,
    val isAdult: Boolean = false,
    val resumePositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastWatchedAt: Long = 0L
)

/**
 * Persistent user favorites & playback progress for Movies and Shows, stored independently
 * of `vod_items` so playlist re-syncs, partial syncs, or transient provider outages can never
 * wipe a user's favorites or watch history.
 */
@Entity(
    tableName = "vod_user_state",
    primaryKeys = ["profileId", "vodType", "streamUrl"]
)
data class VodUserStateEntity(
    val profileId: Long,
    val vodType: String,
    val streamUrl: String,
    val isFavorite: Boolean = false,
    val favoritedAt: Long = 0L,
    val lastWatchedAt: Long = 0L,
    val resumePositionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Entity(
    tableName = "series_episodes",
    indices = [
        Index(value = ["profileId", "seriesId"])
    ]
)
data class SeriesEpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val seriesId: Long,
    val episodeStreamId: String = "",
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val plot: String = "",
    val thumbnailUrl: String? = null,
    val streamUrl: String,
    val durationMs: Long = 0L,
    val resumePositionMs: Long = 0L,
    val lastWatchedAt: Long = 0L
)

@Entity(
    tableName = "sports_channel_pins",
    indices = [Index(value = ["profileId", "matchKey"], unique = true)]
)
data class SportsChannelPinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val matchKey: String, // normalized network or team name (e.g., "espn", "lakers")
    val channelId: Long
)

enum class CategoryScope(val label: String) {
    LIVE("Live TV"),
    MOVIE("Movies"),
    SERIES("Shows")
}

@Entity(
    tableName = "hidden_categories",
    indices = [Index(value = ["profileId", "scope", "categoryName"], unique = true)]
)
data class HiddenCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val scope: String, // CategoryScope.name ("LIVE", "MOVIE", "SERIES")
    val categoryName: String
)

@Entity(
    tableName = "simkl_watchlist",
    indices = [
        Index(value = ["mediaType", "status"]),
        Index(value = ["normalizedTitle"]),
        Index(value = ["imdbId"]),
        Index(value = ["tmdbId"])
    ]
)
data class SimklWatchlistEntity(
    @PrimaryKey val simklId: Long,
    val mediaType: String, // VodType.MOVIE.name or VodType.SERIES.name
    val simklType: String, // "movie", "show", or "anime"
    val status: String, // "watching", "plantowatch", "hold", "completed", "dropped"
    val title: String,
    val normalizedTitle: String,
    val year: Int = 0,
    val slug: String = "",
    val imdbId: String = "",
    val tmdbId: String = "",
    val posterPath: String = "",
    val watchedEpisodesCount: Int = 0,
    val totalEpisodesCount: Int = 0,
    val nextToWatch: String = "",
    val lastWatchedAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

@Entity(
    tableName = "simkl_watched_episodes",
    primaryKeys = ["simklShowId", "season", "episode"],
    indices = [Index(value = ["simklShowId"])]
)
data class SimklWatchedEpisodeEntity(
    val simklShowId: Long,
    val season: Int,
    val episode: Int,
    val watchedAtMs: Long = 0L
)

@Entity(
    tableName = "simkl_playback",
    indices = [
        Index(value = ["mediaType", "normalizedTitle"]),
        Index(value = ["simklId"])
    ]
)
data class SimklPlaybackEntity(
    @PrimaryKey val playbackId: Long,
    val mediaType: String, // "MOVIE" or "EPISODE"
    val simklId: Long,
    val title: String,
    val normalizedTitle: String,
    val year: Int = 0,
    val imdbId: String = "",
    val tmdbId: String = "",
    val season: Int = 0,
    val episode: Int = 0,
    val progressPercent: Double = 0.0,
    val pausedAtMs: Long = 0L
)

