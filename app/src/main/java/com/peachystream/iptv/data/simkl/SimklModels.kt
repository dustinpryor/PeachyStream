package com.peachystream.iptv.data.simkl

import com.peachystream.iptv.data.local.SimklPlaybackEntity
import com.peachystream.iptv.data.local.SimklWatchlistEntity
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.remote.TmdbApiClient
import com.peachystream.iptv.player.VodResumeHelper
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

enum class SimklWatchlistStatus(
    val apiKey: String,
    val label: String,
    val supportsMovies: Boolean,
    val supportsShows: Boolean
) {
    WATCHING("watching", "Watching", supportsMovies = false, supportsShows = true),
    PLAN_TO_WATCH("plantowatch", "Plan to Watch", supportsMovies = true, supportsShows = true),
    HOLD("hold", "On Hold", supportsMovies = false, supportsShows = true),
    COMPLETED("completed", "Completed", supportsMovies = true, supportsShows = true),
    DROPPED("dropped", "Dropped", supportsMovies = true, supportsShows = true);

    companion object {
        fun fromApiKey(raw: String?): SimklWatchlistStatus? {
            val key = raw?.trim()?.lowercase(Locale.US) ?: return null
            return entries.firstOrNull { it.apiKey == key }
        }

        fun optionsFor(vodType: VodType): List<SimklWatchlistStatus> =
            if (vodType == VodType.MOVIE) {
                entries.filter { it.supportsMovies }
            } else {
                entries.filter { it.supportsShows }
            }
    }
}

data class SimklDeviceCodeResponse(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String,
    val expiresInSec: Int,
    val intervalSec: Int
)

data class SimklTokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSec: Long,
    val scope: String = ""
)

sealed class SimklTokenPollResult {
    data class Approved(val token: SimklTokenResponse) : SimklTokenPollResult()
    data object Pending : SimklTokenPollResult()
    data class SlowDown(val extraDelaySec: Int = 5) : SimklTokenPollResult()
    data object Expired : SimklTokenPollResult()
    data object Denied : SimklTokenPollResult()
    data class Error(val message: String) : SimklTokenPollResult()
}

data class SimklUserSettings(
    val username: String,
    val accountType: String = "",
    val accountId: Long = 0L
)

data class SimklCategoryActivities(
    val all: String = "",
    val watching: String = "",
    val plantowatch: String = "",
    val hold: String = "",
    val completed: String = "",
    val dropped: String = "",
    val removedFromList: String = "",
    val ratedAt: String = "",
    val playback: String = ""
) {
    fun listChangedSince(previous: SimklCategoryActivities?): Boolean {
        if (previous == null) return true
        return watching != previous.watching ||
            plantowatch != previous.plantowatch ||
            hold != previous.hold ||
            completed != previous.completed ||
            dropped != previous.dropped
    }

    fun removedChangedSince(previous: SimklCategoryActivities?): Boolean {
        if (previous == null) return false
        return removedFromList.isNotBlank() && removedFromList != previous.removedFromList
    }

    fun playbackChangedSince(previous: SimklCategoryActivities?): Boolean {
        if (previous == null) return true
        return playback.isNotBlank() && playback != previous.playback
    }
}

data class SimklActivitiesSnapshot(
    val all: String = "",
    val settingsAll: String = "",
    val tvShows: SimklCategoryActivities = SimklCategoryActivities(),
    val anime: SimklCategoryActivities = SimklCategoryActivities(),
    val movies: SimklCategoryActivities = SimklCategoryActivities(),
    val rawJson: String = ""
)

data class SimklMediaRef(
    val title: String,
    val year: Int = 0,
    val vodType: VodType,
    val simklId: Long = 0L,
    val simklType: String = if (vodType == VodType.MOVIE) "movie" else "show",
    val imdbId: String = "",
    val tmdbId: String = ""
)

data class SimklAllItemsPayload(
    val watchlistItems: List<SimklWatchlistEntity>,
    val watchedEpisodes: List<com.peachystream.iptv.data.local.SimklWatchedEpisodeEntity>,
    val activeSimklIds: Set<Long>
)

data class SimklMatchedVod(
    val vod: VodItemEntity,
    val watchlist: SimklWatchlistEntity
)

data class SimklSyncOutcome(
    val synced: Boolean,
    val skippedBecauseUpToDate: Boolean = false,
    val watchlistCount: Int = 0,
    val playbackCount: Int = 0,
    val mergedLocalProgressCount: Int = 0,
    val message: String = ""
)

data class SimklProgressResolution(
    val resumePositionMs: Long,
    val lastWatchedAtMs: Long,
    val source: Source
) {
    enum class Source { LOCAL, SIMKL, NONE }
}

object SimklTimestampParser {
    private val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd HH:mm:ss"
    )

    fun parseIsoUtcMs(raw: String?): Long {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return 0L
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }
                val parsed = fmt.parse(text)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return 0L
    }
}

object SimklLibraryMatcher {

    private val nonAlphaNumRegex = Regex("""[^a-z0-9\s]""")
    private val multiSpaceRegex = Regex("""\s+""")
    private val leadingArticleRegex = Regex("""^(?:the|a|an)\s+""")

    fun normalizeTitle(rawTitle: String): String {
        val (cleaned, _) = TmdbApiClient.cleanSearchTitle(rawTitle)
        val base = cleaned.ifBlank { rawTitle }
            .lowercase(Locale.US)
            .replace("&", " and ")
            .replace(nonAlphaNumRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
        return base
    }

    fun normalizeWithoutLeadingArticle(normalized: String): String =
        normalized.replace(leadingArticleRegex, "").trim()

    fun extractYear(rawTitle: String, yearHint: String = ""): Int {
        val direct = yearHint.trim().take(4).toIntOrNull()
        if (direct != null && direct in 1900..2100) return direct
        val (_, parsed) = TmdbApiClient.cleanSearchTitle(rawTitle)
        return parsed?.toIntOrNull()?.takeIf { it in 1900..2100 } ?: 0
    }

    /**
     * Picks a focused SQL LIKE fragment from a Simkl title so Room can quickly narrow down
     * candidates in huge 50k+ IPTV VOD libraries without scanning everything in RAM.
     */
    fun buildSqlSearchFragment(title: String): String {
        val (cleaned, _) = TmdbApiClient.cleanSearchTitle(title)
        val base = cleaned.ifBlank { title }.trim()
        val words = base.split(Regex("""\s+"""))
            .map { it.trim('.', ':', '-', ',', '!', '?', '\'', '"', '(', ')') }
            .filter { it.length >= 3 }
        if (words.isEmpty()) return base.take(24)
        // Prefer the longest distinctive word (avoids matching "The", "Of", etc.)
        return words.maxByOrNull { it.length } ?: base.take(24)
    }

    fun isTitleAndYearMatch(
        vodNormalized: String,
        vodYear: Int,
        simklNormalized: String,
        simklYear: Int
    ): Boolean {
        if (vodNormalized.isBlank() || simklNormalized.isBlank()) return false
        val exactMatch = vodNormalized == simklNormalized ||
            normalizeWithoutLeadingArticle(vodNormalized) == normalizeWithoutLeadingArticle(simklNormalized)
        if (!exactMatch) return false
        if (vodYear > 0 && simklYear > 0 && abs(vodYear - simklYear) > 1) return false
        return true
    }

    fun matchVodToWatchlist(
        vod: VodItemEntity,
        watchlist: List<SimklWatchlistEntity>,
        imdbIdHint: String = "",
        tmdbIdHint: String = ""
    ): SimklWatchlistEntity? {
        if (watchlist.isEmpty()) return null
        val targetMediaType = vod.vodType
        val sameType = watchlist.filter { it.mediaType == targetMediaType }
        if (sameType.isEmpty()) return null

        val cleanImdb = imdbIdHint.trim().lowercase(Locale.US)
        if (cleanImdb.startsWith("tt")) {
            sameType.firstOrNull { it.imdbId.equals(cleanImdb, ignoreCase = true) }?.let { return it }
        }
        val cleanTmdb = tmdbIdHint.trim()
        if (cleanTmdb.isNotBlank() && cleanTmdb != "0") {
            sameType.firstOrNull { it.tmdbId == cleanTmdb }?.let { return it }
        }

        val vodNorm = normalizeTitle(vod.name)
        val vodYear = extractYear(vod.name, vod.releaseYear)
        val candidates = sameType.filter { entry ->
            isTitleAndYearMatch(vodNorm, vodYear, entry.normalizedTitle, entry.year)
        }
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()
        return candidates.minByOrNull { entry ->
            if (vodYear > 0 && entry.year > 0) abs(vodYear - entry.year) else 10
        }
    }

    fun pickBestVodCandidateForWatchlist(
        entry: SimklWatchlistEntity,
        candidates: List<VodItemEntity>
    ): VodItemEntity? {
        val matching = candidates.filter { vod ->
            vod.vodType == entry.mediaType && isTitleAndYearMatch(
                vodNormalized = normalizeTitle(vod.name),
                vodYear = extractYear(vod.name, vod.releaseYear),
                simklNormalized = entry.normalizedTitle,
                simklYear = entry.year
            )
        }
        if (matching.isEmpty()) return null
        return matching.maxByOrNull { vod ->
            var score = 0
            val vodYear = extractYear(vod.name, vod.releaseYear)
            if (vodYear > 0 && entry.year > 0 && vodYear == entry.year) score += 25
            if (!vod.posterUrl.isNullOrBlank()) score += 5
            if (vod.name.contains("4k", ignoreCase = true) || vod.name.contains("uhd", ignoreCase = true)) score += 3
            if (vod.name.contains("en", ignoreCase = true) || vod.name.contains("us", ignoreCase = true)) score += 2
            if (vod.lastWatchedAt > 0L) score += 10
            score
        }
    }

    fun matchPlaybackForMovie(
        vod: VodItemEntity,
        playbacks: List<SimklPlaybackEntity>,
        simklIdHint: Long = 0L,
        imdbIdHint: String = "",
        tmdbIdHint: String = ""
    ): SimklPlaybackEntity? {
        val moviePlaybacks = playbacks.filter { it.mediaType == "MOVIE" }
        if (moviePlaybacks.isEmpty()) return null
        if (simklIdHint > 0L) {
            moviePlaybacks.firstOrNull { it.simklId == simklIdHint }?.let { return it }
        }
        if (imdbIdHint.startsWith("tt", ignoreCase = true)) {
            moviePlaybacks.firstOrNull { it.imdbId.equals(imdbIdHint, ignoreCase = true) }?.let { return it }
        }
        if (tmdbIdHint.isNotBlank() && tmdbIdHint != "0") {
            moviePlaybacks.firstOrNull { it.tmdbId == tmdbIdHint }?.let { return it }
        }
        val vodNorm = normalizeTitle(vod.name)
        val vodYear = extractYear(vod.name, vod.releaseYear)
        return moviePlaybacks
            .filter { isTitleAndYearMatch(vodNorm, vodYear, it.normalizedTitle, it.year) }
            .maxByOrNull { it.pausedAtMs }
    }

    fun matchPlaybackForEpisode(
        seriesTitle: String,
        seriesYearHint: String,
        season: Int,
        episode: Int,
        playbacks: List<SimklPlaybackEntity>,
        simklShowIdHint: Long = 0L,
        imdbIdHint: String = "",
        tmdbIdHint: String = ""
    ): SimklPlaybackEntity? {
        if (season <= 0 || episode <= 0) return null
        val epPlaybacks = playbacks.filter {
            it.mediaType == "EPISODE" && it.season == season && it.episode == episode
        }
        if (epPlaybacks.isEmpty()) return null
        if (simklShowIdHint > 0L) {
            epPlaybacks.firstOrNull { it.simklId == simklShowIdHint }?.let { return it }
        }
        if (imdbIdHint.startsWith("tt", ignoreCase = true)) {
            epPlaybacks.firstOrNull { it.imdbId.equals(imdbIdHint, ignoreCase = true) }?.let { return it }
        }
        if (tmdbIdHint.isNotBlank() && tmdbIdHint != "0") {
            epPlaybacks.firstOrNull { it.tmdbId == tmdbIdHint }?.let { return it }
        }
        val seriesNorm = normalizeTitle(seriesTitle)
        val seriesYear = extractYear(seriesTitle, seriesYearHint)
        return epPlaybacks
            .filter { isTitleAndYearMatch(seriesNorm, seriesYear, it.normalizedTitle, it.year) }
            .maxByOrNull { it.pausedAtMs }
    }

    /**
     * Resolves two-way progress using **newest progress wins**:
     * - Compares `localLastWatchedAtMs` vs `simklPausedAtMs`.
     * - If Simkl is newer (and has a valid progress between 1% and 94% with known durationMs > 0),
     *   converts Simkl's percentage into a resume timestamp in milliseconds.
     * - Otherwise keeps the local resume position untouched.
     */
    fun resolveNewestProgress(
        localPositionMs: Long,
        localDurationMs: Long,
        localLastWatchedAtMs: Long,
        simklProgressPercent: Double?,
        simklPausedAtMs: Long
    ): SimklProgressResolution {
        val localEffective = VodResumeHelper.effectiveResumeMs(localPositionMs, localDurationMs)
        val hasValidSimkl = simklProgressPercent != null &&
            simklProgressPercent >= 1.0 &&
            simklProgressPercent < 95.0 &&
            simklPausedAtMs > 0L

        if (hasValidSimkl && simklPausedAtMs > localLastWatchedAtMs && localDurationMs > 0L) {
            val simklPosMs = ((simklProgressPercent!! / 100.0) * localDurationMs).roundToLong()
            val effectiveSimkl = VodResumeHelper.effectiveResumeMs(simklPosMs, localDurationMs)
            if (effectiveSimkl > 0L) {
                return SimklProgressResolution(
                    resumePositionMs = effectiveSimkl,
                    lastWatchedAtMs = simklPausedAtMs,
                    source = SimklProgressResolution.Source.SIMKL
                )
            }
        }

        return if (localEffective > 0L) {
            SimklProgressResolution(
                resumePositionMs = localEffective,
                lastWatchedAtMs = localLastWatchedAtMs,
                source = SimklProgressResolution.Source.LOCAL
            )
        } else {
            SimklProgressResolution(
                resumePositionMs = 0L,
                lastWatchedAtMs = maxOf(localLastWatchedAtMs, simklPausedAtMs),
                source = SimklProgressResolution.Source.NONE
            )
        }
    }

    /**
     * Computes progress percentage 0.0..100.0 for Simkl scrobbling.
     */
    fun computeProgressPercent(positionMs: Long, durationMs: Long): Double {
        if (durationMs <= 0L) return 0.0
        return ((positionMs.coerceAtLeast(0L).toDouble() / durationMs.toDouble()) * 100.0)
            .coerceIn(0.0, 100.0)
    }

    /**
     * Filters Simkl watchlist entries for the user's active shelves ("Watching" & "Plan to Watch"),
     * respecting Simkl's rule to hide caught-up shows (`status == "watching"` with blank `nextToWatch`).
     */
    fun isActiveShelfEntry(entry: SimklWatchlistEntity): Boolean {
        return when (entry.status.lowercase(Locale.US)) {
            "plantowatch" -> true
            "watching" -> {
                if (entry.mediaType == VodType.SERIES.name && entry.totalEpisodesCount > 0) {
                    entry.nextToWatch.isNotBlank() || entry.watchedEpisodesCount < entry.totalEpisodesCount
                } else {
                    true
                }
            }
            else -> false
        }
    }
}
