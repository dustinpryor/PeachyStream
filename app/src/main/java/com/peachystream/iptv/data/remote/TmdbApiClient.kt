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
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class VodCastMember(
    val name: String,
    val character: String = "",
    val profileUrl: String? = null,
    val personId: Long = 0L
)

data class TmdbRelatedHint(
    val tmdbId: Long = 0L,
    val title: String,
    val vodType: VodType,
    val releaseYear: String = "",
    val rating: String = "",
    val posterUrl: String? = null
)

data class ActorCreditItem(
    val tmdbId: Long = 0L,
    val title: String,
    val vodType: VodType,
    val character: String = "",
    val releaseYear: String = "",
    val rating: String = "",
    val popularity: Double = 0.0,
    val posterUrl: String? = null
)

data class ActorFilmography(
    val personId: Long = 0L,
    val name: String,
    val profileUrl: String? = null,
    val biography: String = "",
    val knownForDepartment: String = "",
    val movies: List<ActorCreditItem> = emptyList(),
    val shows: List<ActorCreditItem> = emptyList()
)

data class VodRichMetadata(
    val title: String,
    val tagline: String = "",
    val overview: String = "",
    val releaseYear: String = "",
    val runtimeMinutes: Int = 0,
    val rating: String = "",
    val voteCount: Int = 0,
    val genres: List<String> = emptyList(),
    val directors: List<String> = emptyList(),
    val creators: List<String> = emptyList(),
    val writers: List<String> = emptyList(),
    val cast: List<VodCastMember> = emptyList(),
    val relatedTitles: List<TmdbRelatedHint> = emptyList(),
    val networksOrStudios: List<String> = emptyList(),
    val status: String = "",
    val numberOfSeasons: Int = 0,
    val numberOfEpisodes: Int = 0,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val sourceLabel: String = "TMDB"
) {
    fun mergeWithFallback(fallback: VodRichMetadata?): VodRichMetadata {
        if (fallback == null) return this
        return copy(
            tagline = tagline.ifBlank { fallback.tagline },
            overview = overview.ifBlank { fallback.overview },
            releaseYear = releaseYear.ifBlank { fallback.releaseYear },
            runtimeMinutes = if (runtimeMinutes > 0) runtimeMinutes else fallback.runtimeMinutes,
            rating = rating.ifBlank { fallback.rating },
            voteCount = if (voteCount > 0) voteCount else fallback.voteCount,
            genres = genres.ifEmpty { fallback.genres },
            directors = directors.ifEmpty { fallback.directors },
            creators = creators.ifEmpty { fallback.creators },
            writers = writers.ifEmpty { fallback.writers },
            cast = cast.ifEmpty { fallback.cast },
            relatedTitles = relatedTitles.ifEmpty { fallback.relatedTitles },
            networksOrStudios = networksOrStudios.ifEmpty { fallback.networksOrStudios },
            status = status.ifBlank { fallback.status },
            numberOfSeasons = if (numberOfSeasons > 0) numberOfSeasons else fallback.numberOfSeasons,
            numberOfEpisodes = if (numberOfEpisodes > 0) numberOfEpisodes else fallback.numberOfEpisodes,
            posterUrl = posterUrl ?: fallback.posterUrl,
            backdropUrl = backdropUrl ?: fallback.backdropUrl
        )
    }
}

class TmdbApiClient(private val okHttpClient: OkHttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val cache = ConcurrentHashMap<String, VodRichMetadata>()
    private val imdbIdCache = ConcurrentHashMap<String, String>()
    private val actorCache = ConcurrentHashMap<String, ActorFilmography>()

    suspend fun resolveImdbId(
        rawTitle: String,
        yearHint: String,
        vodType: VodType,
        apiKey: String
    ): String? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext null

        val (cleanTitle, parsedYear) = cleanSearchTitle(rawTitle)
        if (cleanTitle.isBlank()) return@withContext null
        val year = yearHint.trim().take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
            ?: parsedYear

        val cacheKey = "${vodType.name}:${cleanTitle.lowercase()}:${year.orEmpty()}"
        imdbIdCache[cacheKey]?.let { return@withContext it }

        val isBearerToken = isV4ReadAccessToken(cleanKey)
        val tmdbId = searchBestMatchId(
            query = cleanTitle,
            year = year,
            vodType = vodType,
            apiKey = cleanKey,
            isBearerToken = isBearerToken
        ) ?: return@withContext null

        val endpoint = if (vodType == VodType.MOVIE) "movie/$tmdbId/external_ids" else "tv/$tmdbId/external_ids"
        val urlBuilder = StringBuilder("$TMDB_API_BASE/$endpoint")
        if (!isBearerToken) {
            urlBuilder.append("?api_key=${enc(cleanKey)}")
        }
        val root = runCatching {
            getJsonObject(urlBuilder.toString(), if (isBearerToken) cleanKey else null)
        }.getOrNull() ?: return@withContext null

        val imdbId = root["imdb_id"].asStringOrEmpty().trim().takeIf { it.startsWith("tt") }
        if (imdbId != null) {
            imdbIdCache[cacheKey] = imdbId
        }
        imdbId
    }

    suspend fun fetchVodDetails(
        rawTitle: String,
        yearHint: String,
        vodType: VodType,
        apiKey: String
    ): Result<VodRichMetadata?> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) return@runCatching null

            val (cleanTitle, parsedYear) = cleanSearchTitle(rawTitle)
            if (cleanTitle.isBlank()) return@runCatching null
            val year = yearHint.trim().take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
                ?: parsedYear

            val cacheKey = "${vodType.name}:${cleanTitle.lowercase()}:${year.orEmpty()}:${cleanKey.takeLast(6)}"
            cache[cacheKey]?.let { return@runCatching it }

            val isBearerToken = isV4ReadAccessToken(cleanKey)
            val tmdbId = searchBestMatchId(
                query = cleanTitle,
                year = year,
                vodType = vodType,
                apiKey = cleanKey,
                isBearerToken = isBearerToken
            ) ?: return@runCatching null

            val details = fetchFullDetailsById(
                tmdbId = tmdbId,
                vodType = vodType,
                apiKey = cleanKey,
                isBearerToken = isBearerToken,
                imdbCacheKey = "${vodType.name}:${cleanTitle.lowercase()}:${year.orEmpty()}"
            )
            if (details != null) {
                cache[cacheKey] = details
            }
            details
        }
    }

    suspend fun fetchActorFilmography(
        personId: Long,
        actorName: String,
        profileUrlHint: String? = null,
        apiKey: String
    ): Result<ActorFilmography?> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            val cleanName = actorName.trim()
            if (cleanKey.isBlank() || (personId <= 0L && cleanName.isBlank())) return@runCatching null

            val cacheKey = "${personId}:${cleanName.lowercase()}:${cleanKey.takeLast(6)}"
            actorCache[cacheKey]?.let { return@runCatching it }

            val isBearerToken = isV4ReadAccessToken(cleanKey)
            val resolvedPersonId = if (personId > 0L) {
                personId
            } else {
                searchPersonId(cleanName, cleanKey, isBearerToken)
            } ?: return@runCatching null

            val urlBuilder = StringBuilder("$TMDB_API_BASE/person/$resolvedPersonId?language=en-US&append_to_response=combined_credits")
            if (!isBearerToken) {
                urlBuilder.append("&api_key=${enc(cleanKey)}")
            }
            val root = getJsonObject(urlBuilder.toString(), if (isBearerToken) cleanKey else null)

            val resolvedName = root["name"].asStringOrEmpty().ifBlank { cleanName }
            val bio = root["biography"].asStringOrEmpty().trim()
            val knownFor = root["known_for_department"].asStringOrEmpty().trim()
            val profilePath = root["profile_path"].asStringOrEmpty()
            val resolvedProfile = profilePath.takeIf { it.isNotBlank() }?.let { "$TMDB_IMG_PROFILE$it" }
                ?: profileUrlHint

            val combinedCredits = root["combined_credits"] as? JsonObject
            val castArr = combinedCredits?.get("cast") as? JsonArray

            val seenMovieIds = HashSet<Long>()
            val seenShowIds = HashSet<Long>()
            val movies = mutableListOf<ActorCreditItem>()
            val shows = mutableListOf<ActorCreditItem>()

            castArr?.forEach { el ->
                val obj = el as? JsonObject ?: return@forEach
                val mediaType = obj["media_type"].asStringOrEmpty().lowercase(Locale.US)
                val id = obj["id"].asStringOrEmpty().toLongOrNull() ?: 0L
                val isMovie = mediaType == "movie"
                val isShow = mediaType == "tv"
                if (!isMovie && !isShow) return@forEach

                val title = if (isMovie) {
                    obj["title"].asStringOrEmpty().ifBlank { obj["original_title"].asStringOrEmpty() }
                } else {
                    obj["name"].asStringOrEmpty().ifBlank { obj["original_name"].asStringOrEmpty() }
                }
                if (title.isBlank()) return@forEach

                if (isMovie && id > 0L && !seenMovieIds.add(id)) return@forEach
                if (isShow && id > 0L && !seenShowIds.add(id)) return@forEach

                val releaseYear = (if (isMovie) obj["release_date"] else obj["first_air_date"])
                    .asStringOrEmpty()
                    .take(4)
                val voteAverage = obj["vote_average"].asDoubleOrNull() ?: 0.0
                val rating = if (voteAverage > 0.0) String.format(Locale.US, "%.1f", voteAverage) else ""
                val popularity = obj["popularity"].asDoubleOrNull() ?: 0.0
                val posterPath = obj["poster_path"].asStringOrEmpty()
                val character = obj["character"].asStringOrEmpty().trim()

                val credit = ActorCreditItem(
                    tmdbId = id,
                    title = title,
                    vodType = if (isMovie) VodType.MOVIE else VodType.SERIES,
                    character = character,
                    releaseYear = releaseYear,
                    rating = rating,
                    popularity = popularity,
                    posterUrl = posterPath.takeIf { it.isNotBlank() }?.let { "$TMDB_IMG_POSTER$it" }
                )
                if (isMovie) movies.add(credit) else shows.add(credit)
            }

            val sortedMovies = movies.sortedWith(
                compareByDescending<ActorCreditItem> { it.popularity }
                    .thenByDescending { it.releaseYear }
            ).take(40)
            val sortedShows = shows.sortedWith(
                compareByDescending<ActorCreditItem> { it.popularity }
                    .thenByDescending { it.releaseYear }
            ).take(40)

            val result = ActorFilmography(
                personId = resolvedPersonId,
                name = resolvedName,
                profileUrl = resolvedProfile,
                biography = bio,
                knownForDepartment = knownFor,
                movies = sortedMovies,
                shows = sortedShows
            )
            actorCache[cacheKey] = result
            result
        }
    }

    private fun searchPersonId(
        actorName: String,
        apiKey: String,
        isBearerToken: Boolean
    ): Long? {
        val urlBuilder = StringBuilder("$TMDB_API_BASE/search/person?query=${enc(actorName)}&language=en-US&page=1")
        if (!isBearerToken) {
            urlBuilder.append("&api_key=${enc(apiKey)}")
        }
        val root = getJsonObject(urlBuilder.toString(), if (isBearerToken) apiKey else null)
        val results = root["results"] as? JsonArray ?: return null
        val first = results.firstOrNull() as? JsonObject ?: return null
        return first["id"].asStringOrEmpty().toLongOrNull()
    }

    fun clearCache() {
        cache.clear()
        imdbIdCache.clear()
        actorCache.clear()
    }

    private fun searchBestMatchId(
        query: String,
        year: String?,
        vodType: VodType,
        apiKey: String,
        isBearerToken: Boolean
    ): Long? {
        val endpoint = if (vodType == VodType.MOVIE) "search/movie" else "search/tv"
        val yearParam = if (vodType == VodType.MOVIE) "year" else "first_air_date_year"

        fun executeSearch(includeYear: Boolean): Long? {
            val urlBuilder = StringBuilder("$TMDB_API_BASE/$endpoint?query=${enc(query)}&language=en-US&page=1")
            if (includeYear && !year.isNullOrBlank()) {
                urlBuilder.append("&$yearParam=${enc(year)}")
            }
            if (!isBearerToken) {
                urlBuilder.append("&api_key=${enc(apiKey)}")
            }
            val root = getJsonObject(urlBuilder.toString(), if (isBearerToken) apiKey else null)
            val results = root["results"] as? JsonArray ?: return null
            val first = results.firstOrNull() as? JsonObject ?: return null
            return first["id"].asStringOrEmpty().toLongOrNull()
        }

        return executeSearch(includeYear = !year.isNullOrBlank())
            ?: if (!year.isNullOrBlank()) executeSearch(includeYear = false) else null
    }

    private fun fetchFullDetailsById(
        tmdbId: Long,
        vodType: VodType,
        apiKey: String,
        isBearerToken: Boolean,
        imdbCacheKey: String = ""
    ): VodRichMetadata? {
        val endpoint = if (vodType == VodType.MOVIE) "movie/$tmdbId" else "tv/$tmdbId"
        val urlBuilder = StringBuilder("$TMDB_API_BASE/$endpoint?language=en-US&append_to_response=credits,external_ids,recommendations,similar")
        if (!isBearerToken) {
            urlBuilder.append("&api_key=${enc(apiKey)}")
        }
        val root = getJsonObject(urlBuilder.toString(), if (isBearerToken) apiKey else null)

        if (imdbCacheKey.isNotBlank()) {
            val externalIds = root["external_ids"] as? JsonObject
            val imdbId = (externalIds?.get("imdb_id")?.asStringOrEmpty() ?: root["imdb_id"].asStringOrEmpty())
                .trim()
                .takeIf { it.startsWith("tt") }
            if (imdbId != null) {
                imdbIdCache[imdbCacheKey] = imdbId
            }
        }

        val title = root["title"].asStringOrEmpty()
            .ifBlank { root["name"].asStringOrEmpty() }
        if (title.isBlank()) return null

        val tagline = root["tagline"].asStringOrEmpty()
        val overview = root["overview"].asStringOrEmpty()
        val releaseYear = root["release_date"].asStringOrEmpty()
            .ifBlank { root["first_air_date"].asStringOrEmpty() }
            .take(4)

        val runtimeMinutes = root["runtime"].asIntOrNull()
            ?: (root["episode_run_time"] as? JsonArray)?.firstOrNull()?.asIntOrNull()
            ?: 0

        val voteAverage = root["vote_average"].asDoubleOrNull() ?: 0.0
        val rating = if (voteAverage > 0.0) String.format(Locale.US, "%.1f", voteAverage) else ""
        val voteCount = root["vote_count"].asIntOrNull() ?: 0
        val status = root["status"].asStringOrEmpty()
        val numSeasons = root["number_of_seasons"].asIntOrNull() ?: 0
        val numEpisodes = root["number_of_episodes"].asIntOrNull() ?: 0

        val genres = (root["genres"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("name").asStringOrEmpty().takeIf { n -> n.isNotBlank() } }
            ?: emptyList()

        val creators = (root["created_by"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("name").asStringOrEmpty().takeIf { n -> n.isNotBlank() } }
            ?.distinct()
            ?: emptyList()

        val credits = root["credits"] as? JsonObject
        val crew = credits?.get("crew") as? JsonArray
        val directors = crew
            ?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val job = obj["job"].asStringOrEmpty()
                if (job.equals("Director", ignoreCase = true)) {
                    obj["name"].asStringOrEmpty().takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
            ?.distinct()
            ?.take(4)
            ?: emptyList()

        val writers = crew
            ?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val dept = obj["department"].asStringOrEmpty()
                val job = obj["job"].asStringOrEmpty()
                if (dept.equals("Writing", ignoreCase = true) ||
                    job.equals("Screenplay", ignoreCase = true) ||
                    job.equals("Writer", ignoreCase = true)
                ) {
                    obj["name"].asStringOrEmpty().takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
            ?.distinct()
            ?.take(4)
            ?: emptyList()

        val cast = (credits?.get("cast") as? JsonArray)
            ?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val name = obj["name"].asStringOrEmpty()
                if (name.isBlank()) return@mapNotNull null
                val character = obj["character"].asStringOrEmpty()
                val profilePath = obj["profile_path"].asStringOrEmpty()
                val personId = obj["id"].asStringOrEmpty().toLongOrNull() ?: 0L
                VodCastMember(
                    name = name,
                    character = character,
                    profileUrl = profilePath.takeIf { it.isNotBlank() }?.let { "$TMDB_IMG_PROFILE$it" },
                    personId = personId
                )
            }
            ?.take(14)
            ?: emptyList()

        val seenRelated = HashSet<Long>()
        val relatedHints = mutableListOf<TmdbRelatedHint>()
        fun collectRelated(blockName: String) {
            val arr = (root[blockName] as? JsonObject)?.get("results") as? JsonArray ?: return
            arr.forEach { el ->
                val obj = el as? JsonObject ?: return@forEach
                val id = obj["id"].asStringOrEmpty().toLongOrNull() ?: 0L
                if (id == tmdbId || (id > 0L && !seenRelated.add(id))) return@forEach
                val relTitle = obj["title"].asStringOrEmpty()
                    .ifBlank { obj["name"].asStringOrEmpty() }
                if (relTitle.isBlank()) return@forEach
                val mediaTypeRaw = obj["media_type"].asStringOrEmpty().lowercase(Locale.US)
                val relType = when (mediaTypeRaw) {
                    "movie" -> VodType.MOVIE
                    "tv" -> VodType.SERIES
                    else -> vodType
                }
                val relYear = obj["release_date"].asStringOrEmpty()
                    .ifBlank { obj["first_air_date"].asStringOrEmpty() }
                    .take(4)
                val relVote = obj["vote_average"].asDoubleOrNull() ?: 0.0
                val relRating = if (relVote > 0.0) String.format(Locale.US, "%.1f", relVote) else ""
                val relPoster = obj["poster_path"].asStringOrEmpty()
                relatedHints.add(
                    TmdbRelatedHint(
                        tmdbId = id,
                        title = relTitle,
                        vodType = relType,
                        releaseYear = relYear,
                        rating = relRating,
                        posterUrl = relPoster.takeIf { it.isNotBlank() }?.let { "$TMDB_IMG_POSTER$it" }
                    )
                )
            }
        }
        collectRelated("recommendations")
        collectRelated("similar")

        val networksOrStudios = ((root["networks"] as? JsonArray) ?: (root["production_companies"] as? JsonArray))
            ?.mapNotNull { (it as? JsonObject)?.get("name").asStringOrEmpty().takeIf { n -> n.isNotBlank() } }
            ?.distinct()
            ?.take(3)
            ?: emptyList()

        val posterPath = root["poster_path"].asStringOrEmpty()
        val backdropPath = root["backdrop_path"].asStringOrEmpty()

        return VodRichMetadata(
            title = title,
            tagline = tagline,
            overview = overview,
            releaseYear = releaseYear,
            runtimeMinutes = runtimeMinutes,
            rating = rating,
            voteCount = voteCount,
            genres = genres,
            directors = directors,
            creators = creators,
            writers = writers,
            cast = cast,
            relatedTitles = relatedHints.take(24),
            networksOrStudios = networksOrStudios,
            status = status,
            numberOfSeasons = numSeasons,
            numberOfEpisodes = numEpisodes,
            posterUrl = posterPath.takeIf { it.isNotBlank() }?.let { "$TMDB_IMG_POSTER$it" },
            backdropUrl = backdropPath.takeIf { it.isNotBlank() }?.let { "$TMDB_IMG_BACKDROP$it" },
            sourceLabel = "TMDB"
        )
    }

    private fun getJsonObject(url: String, bearerToken: String?): JsonObject {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "PeachyStream/1.0")
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        okHttpClient.newCall(builder.build()).execute().use { resp ->
            if (resp.code == 401) {
                throw IllegalStateException("Invalid TMDB API key (HTTP 401). Check your key in Settings.")
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("TMDB request failed (HTTP ${resp.code})")
            }
            val body = resp.body?.string().orEmpty()
            return json.parseToJsonElement(body).jsonObject
        }
    }

    private fun JsonElement?.asStringOrEmpty(): String {
        return (this as? JsonPrimitive)?.contentOrNull?.takeUnless { it == "null" }.orEmpty()
    }

    private fun JsonElement?.asIntOrNull(): Int? {
        return (this as? JsonPrimitive)?.intOrNull ?: asStringOrEmpty().toIntOrNull()
    }

    private fun JsonElement?.asDoubleOrNull(): Double? {
        return (this as? JsonPrimitive)?.doubleOrNull ?: asStringOrEmpty().toDoubleOrNull()
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        private const val TMDB_API_BASE = "https://api.themoviedb.org/3"
        private const val TMDB_IMG_POSTER = "https://image.tmdb.org/t/p/w500"
        private const val TMDB_IMG_BACKDROP = "https://image.tmdb.org/t/p/w780"
        private const val TMDB_IMG_PROFILE = "https://image.tmdb.org/t/p/w185"

        private val leadingPrefixRegex = Regex(
            """^\|?\s*(?:EN|ENG|US|USA|UK|CA|AU|FR|ES|DE|IT|PT|NL|TR|AR|IN|RU|PL|4K|UHD|FHD|HD|SD|VOD|MULTI|NF|NETFLIX|AMZN|AMAZON|HBO|MAX|HULU|DISNEY\+?|APPLE\s*TV\+?|PARAMOUNT\+?|PEACOCK)\s*[:|\-–—]\s*""",
            RegexOption.IGNORE_CASE
        )
        private val bracketTagRegex = Regex("""\[[^\]]*]""")
        private val yearInParensRegex = Regex("""\(((?:19|20)\d{2})\)""")
        private val trailingYearRegex = Regex("""[\s.\-_]+((?:19|20)\d{2})$""")
        private val qualityNoiseRegex = Regex(
            """\b(?:4k|uhd|fhd|hd|sd|2160p|1080p|720p|480p|hdr10?|dolby|atmos|hevc|h\.?265|h\.?264|x265|x264|bluray|blu-ray|web-?dl|webrip|multi|dual|subbed|dubbed|extended|unrated|remastered)\b""",
            RegexOption.IGNORE_CASE
        )

        fun isV4ReadAccessToken(key: String): Boolean {
            val trimmed = key.trim()
            return trimmed.length > 45 && trimmed.count { it == '.' } >= 2
        }

        /**
         * Strips IPTV provider prefixes, quality tags, and extracts release year from noisy VOD names
         * like "US | Dune: Part Two (2024) [4K HDR]" -> ("Dune: Part Two", "2024").
         */
        fun cleanSearchTitle(rawTitle: String): Pair<String, String?> {
            var working = rawTitle.trim()
            var extractedYear: String? = null

            // Strip repeated leading provider tags (e.g. "US | 4K | Breaking Bad", "|US| Breaking Bad")
            repeat(3) {
                val stripped = working.replace(leadingPrefixRegex, "").trim()
                if (stripped == working) return@repeat
                working = stripped
            }

            // Extract year in parentheses e.g. (2024)
            yearInParensRegex.find(working)?.let { match ->
                extractedYear = match.groupValues[1]
                working = working.replace(match.value, " ")
            }

            // Remove bracketed tags like [4K], [MULTI-SUB], [EN]
            working = working.replace(bracketTagRegex, " ")

            // Remove standalone quality/codec tags
            working = working.replace(qualityNoiseRegex, " ")

            // Clean up trailing standalone year if we didn't find one in parens
            working = working.replace(Regex("""\s+"""), " ").trim().trim('-', '|', ':', ' ')
            if (extractedYear == null) {
                trailingYearRegex.find(working)?.let { match ->
                    val candidateTitle = working.removeSuffix(match.value).trim()
                    if (candidateTitle.length >= 2) {
                        extractedYear = match.groupValues[1]
                        working = candidateTitle
                    }
                }
            }

            return working.replace(Regex("""\s+"""), " ").trim() to extractedYear
        }
    }
}
