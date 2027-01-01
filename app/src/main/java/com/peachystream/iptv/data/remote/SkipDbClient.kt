package com.peachystream.iptv.data.remote

import com.peachystream.iptv.data.local.VodType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

enum class SkipSegmentType(val apiKey: String, val buttonLabel: String, val skippedLabel: String) {
    RECAP("recap", "Skip Recap", "Skipped Recap"),
    INTRO("intro", "Skip Intro", "Skipped Intro"),
    OUTRO("outro", "Skip Credits", "Skipped Credits"),
    PREVIEW("preview", "Skip Preview", "Skipped Preview")
}

data class SkipSegment(
    val type: SkipSegmentType,
    val startMs: Long,
    val endMs: Long,
    val match: String = "exact",
    val confidence: Double = 1.0
)

data class SkipSegmentsResult(
    val imdbId: String,
    val segments: List<SkipSegment>,
    val introLengthEstimateMs: Long? = null
) {
    /**
     * Returns the currently active skippable segment at [positionMs], leaving a small 1.5s tail
     * buffer so the button hides right before the segment naturally finishes.
     */
    fun activeSegmentAt(positionMs: Long): SkipSegment? {
        return segments.firstOrNull { seg ->
            positionMs >= seg.startMs && positionMs < (seg.endMs - 1_500L).coerceAtLeast(seg.startMs + 500L)
        }
    }
}

/**
 * Open, zero-key client for https://api.skipdb.tv providing crowdsourced Intro, Recap,
 * End Credits (Outro), and Preview skip timestamps for Movies and TV Shows.
 */
class SkipDbClient(
    private val okHttpClient: OkHttpClient,
    private val tmdbApiClient: TmdbApiClient
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val imdbCache = ConcurrentHashMap<String, String>()
    private val segmentCache = ConcurrentHashMap<String, SkipSegmentsResult>()

    suspend fun fetchSegmentsForTitle(
        rawTitle: String,
        yearHint: String,
        isSeries: Boolean,
        season: Int = 0,
        episode: Int = 0,
        durationMs: Long = 0L,
        tmdbApiKey: String = ""
    ): SkipSegmentsResult? = withContext(Dispatchers.IO) {
        val (cleanTitle, parsedYear) = TmdbApiClient.cleanSearchTitle(rawTitle)
        if (cleanTitle.isBlank()) return@withContext null
        val year = yearHint.trim().take(4).takeIf { it.length == 4 && it.all(Char::isDigit) } ?: parsedYear

        val imdbId = resolveImdbId(
            cleanTitle = cleanTitle,
            year = year,
            isSeries = isSeries,
            tmdbApiKey = tmdbApiKey
        ) ?: return@withContext null

        fetchSegmentsByImdbId(
            imdbId = imdbId,
            season = if (isSeries && season > 0) season else null,
            episode = if (isSeries && episode > 0) episode else null,
            durationMs = durationMs
        )
    }

    suspend fun fetchSegmentsByImdbId(
        imdbId: String,
        season: Int? = null,
        episode: Int? = null,
        durationMs: Long = 0L
    ): SkipSegmentsResult? = withContext(Dispatchers.IO) {
        val cleanImdb = imdbId.trim().lowercase()
        if (!IMDB_REGEX.matches(cleanImdb)) return@withContext null

        val durationSec = if (durationMs >= 10_000L) (durationMs / 1000L) else null
        val cacheKey = "$cleanImdb:${season ?: 0}:${episode ?: 0}:${durationSec?.div(5) ?: 0}"
        segmentCache[cacheKey]?.let { return@withContext it }

        val url = buildString {
            append("$SKIPDB_API_BASE/api/segments?imdb_id=${enc(cleanImdb)}&adjust=conservative")
            if (season != null && episode != null && season > 0 && episode > 0) {
                append("&season=$season&episode=$episode")
            }
            if (durationSec != null) {
                append("&duration=$durationSec")
            }
        }

        val body = executeGet(url) ?: return@withContext null
        val parsed = parseSegmentsJson(body, fallbackImdbId = cleanImdb, streamDurationMs = durationMs)
            ?: return@withContext null
        segmentCache[cacheKey] = parsed
        parsed
    }

    private suspend fun resolveImdbId(
        cleanTitle: String,
        year: String?,
        isSeries: Boolean,
        tmdbApiKey: String
    ): String? {
        val cacheKey = "${if (isSeries) "series" else "movie"}:${cleanTitle.lowercase()}:${year.orEmpty()}"
        imdbCache[cacheKey]?.let { return it }

        // 1. If the user configured a TMDB key, resolve exact IMDb ID via TMDB external_ids first
        if (tmdbApiKey.isNotBlank()) {
            val fromTmdb = runCatching {
                tmdbApiClient.resolveImdbId(
                    rawTitle = cleanTitle,
                    yearHint = year.orEmpty(),
                    vodType = if (isSeries) VodType.SERIES else VodType.MOVIE,
                    apiKey = tmdbApiKey
                )
            }.getOrNull()
            if (!fromTmdb.isNullOrBlank() && IMDB_REGEX.matches(fromTmdb.lowercase())) {
                val normalized = fromTmdb.lowercase()
                imdbCache[cacheKey] = normalized
                return normalized
            }
        }

        // 2. Open SkipDB title search (no API key required!) — resolves IMDb IDs directly from SkipDB's DB
        val searchBody = executeGet("$SKIPDB_API_BASE/api/titles/search?q=${enc(cleanTitle)}") ?: return null
        val matchedImdb = parseBestImdbIdFromSearchJson(
            rawJson = searchBody,
            expectedTitle = cleanTitle,
            expectedYear = year?.toIntOrNull(),
            isSeries = isSeries
        ) ?: return null

        imdbCache[cacheKey] = matchedImdb
        return matchedImdb
    }

    private fun executeGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "PeachyStream/1.0 (Android)")
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    fun parseBestImdbIdFromSearchJson(
        rawJson: String,
        expectedTitle: String,
        expectedYear: Int?,
        isSeries: Boolean
    ): String? {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return null
        val expectedMedia = if (isSeries) "series" else "movie"
        val expectedNorm = normalizeTitle(expectedTitle)

        val candidates = mutableListOf<JsonObject>()
        // SkipDB's `local` array holds titles already in SkipDB with guaranteed `imdb_id`
        (root["local"] as? JsonArray)?.mapNotNullTo(candidates) { it as? JsonObject }
        (root["results"] as? JsonArray)?.mapNotNullTo(candidates) { it as? JsonObject }

        var bestImdb: String? = null
        var bestScore = Int.MIN_VALUE

        for (obj in candidates) {
            val imdb = obj["imdb_id"].str().ifBlank { obj["imdbId"].str() }.trim().lowercase()
            if (!IMDB_REGEX.matches(imdb)) continue

            val name = obj["name"].str().ifBlank { obj["title"].str() }
            val mediaType = obj["mediaType"].str().ifBlank { obj["media_type"].str() }.lowercase()
            val year = obj["year"].intOrNull()

            var score = 0
            if (mediaType == expectedMedia) {
                score += 40
            } else if (mediaType.isNotBlank() && mediaType != expectedMedia) {
                score -= 50
            }

            val candNorm = normalizeTitle(name)
            when {
                candNorm == expectedNorm -> score += 100
                candNorm.startsWith(expectedNorm) || expectedNorm.startsWith(candNorm) -> score += 55
                candNorm.contains(expectedNorm) || expectedNorm.contains(candNorm) -> score += 30
                else -> score -= 20
            }

            if (expectedYear != null && year != null) {
                val diff = kotlin.math.abs(expectedYear - year)
                score += when {
                    diff == 0 -> 35
                    diff == 1 -> 15
                    else -> -25
                }
            }

            if (score > bestScore) {
                bestScore = score
                bestImdb = imdb
            }
        }

        return if (bestScore >= 20) bestImdb else null
    }

    fun parseSegmentsJson(
        rawJson: String,
        fallbackImdbId: String = "",
        streamDurationMs: Long = 0L
    ): SkipSegmentsResult? {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return null
        val imdbId = root["imdb_id"].str().ifBlank { fallbackImdbId }
        val segmentsObj = root["segments"] as? JsonObject ?: return null
        val introEstimateMs = root["intro_length_estimate_ms"].longOrNull()?.takeIf { it > 0L }

        val parsed = mutableListOf<SkipSegment>()
        for (type in SkipSegmentType.entries) {
            val segObj = segmentsObj[type.apiKey] as? JsonObject ?: continue
            val match = segObj["match"].str().lowercase().ifBlank { "exact" }
            if (match == "out-of-range") continue

            val startMs = segObj["start_ms"].longOrNull()
                ?: segObj["start_sec"].doubleOrNull()?.times(1000.0)?.toLong()
                ?: continue
            var endMs = segObj["end_ms"].longOrNull()
                ?: segObj["end_sec"].doubleOrNull()?.times(1000.0)?.toLong()
                ?: if (type == SkipSegmentType.OUTRO && streamDurationMs > startMs) streamDurationMs else continue

            // Sentinel (0, 0) means "confirmed no segment of this type"
            if (startMs == 0L && endMs == 0L) continue
            if (startMs < 0L) continue

            if (type == SkipSegmentType.OUTRO && streamDurationMs > 0L && endMs > streamDurationMs) {
                endMs = streamDurationMs
            }
            if (endMs <= startMs + 2_000L) continue

            val confidence = segObj["confidence"].doubleOrNull() ?: 1.0
            parsed.add(
                SkipSegment(
                    type = type,
                    startMs = startMs,
                    endMs = endMs,
                    match = match,
                    confidence = confidence
                )
            )
        }

        return SkipSegmentsResult(
            imdbId = imdbId,
            segments = parsed.sortedBy { it.startMs },
            introLengthEstimateMs = introEstimateMs
        )
    }

    private fun normalizeTitle(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun JsonElement?.str(): String =
        (this as? JsonPrimitive)?.contentOrNull?.takeUnless { it == "null" }.orEmpty()

    private fun JsonElement?.longOrNull(): Long? =
        (this as? JsonPrimitive)?.longOrNull ?: (this as? JsonPrimitive)?.doubleOrNull?.toLong()

    private fun JsonElement?.doubleOrNull(): Double? =
        (this as? JsonPrimitive)?.doubleOrNull

    private fun JsonElement?.intOrNull(): Int? =
        (this as? JsonPrimitive)?.intOrNull

    companion object {
        const val SKIPDB_API_BASE = "https://api.skipdb.tv"
        private val IMDB_REGEX = Regex("""^tt\d{6,10}$""")
    }
}
