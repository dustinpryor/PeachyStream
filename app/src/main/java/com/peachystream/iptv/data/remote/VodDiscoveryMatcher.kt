package com.peachystream.iptv.data.remote

import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import java.util.Locale
import kotlin.math.abs

data class LinkedVodCredit(
    val title: String,
    val vodType: VodType,
    val character: String = "",
    val releaseYear: String = "",
    val rating: String = "",
    val posterUrl: String? = null,
    val popularity: Double = 0.0,
    val matchedItem: VodItemEntity? = null
)

data class LinkedActorFilmography(
    val actorName: String,
    val profileUrl: String? = null,
    val biography: String = "",
    val knownForDepartment: String = "",
    val movies: List<LinkedVodCredit> = emptyList(),
    val shows: List<LinkedVodCredit> = emptyList(),
    val isFromTmdb: Boolean = false
)

/**
 * Pure-Kotlin matching and ranking engine for:
 * 1. Linking TMDB related/similar titles to playable items in the user's IPTV library + local fallback.
 * 2. Building actor filmographies sorted cleanly into Movies and Shows with in-library links first.
 */
object VodDiscoveryMatcher {

    private val nonAlnumRegex = Regex("""[^a-z0-9\s]""")
    private val multiSpaceRegex = Regex("""\s+""")

    fun normalizeTitle(raw: String): String {
        val (cleaned, _) = TmdbApiClient.cleanSearchTitle(raw)
        return cleaned
            .lowercase(Locale.US)
            .replace("&", " and ")
            .replace(nonAlnumRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun matchLibraryItem(
        targetTitle: String,
        targetYear: String,
        targetType: VodType,
        candidates: List<VodItemEntity>,
        excludeId: Long = -1L
    ): VodItemEntity? {
        val normTarget = normalizeTitle(targetTitle)
        if (normTarget.length < 2) return null

        val targetYearInt = targetYear.trim().take(4).toIntOrNull()
        var bestItem: VodItemEntity? = null
        var bestScore = 0

        for (candidate in candidates) {
            if (candidate.id == excludeId) continue
            val normCand = normalizeTitle(candidate.name)
            if (normCand.isEmpty()) continue

            val exactMatch = normCand == normTarget
            val closeMatch = !exactMatch && normTarget.length >= 6 &&
                (normCand.startsWith("$normTarget ") || normTarget.startsWith("$normCand "))
            if (!exactMatch && !closeMatch) continue

            var score = if (exactMatch) 1_000 else 650
            if (candidate.vodType.equals(targetType.name, ignoreCase = true)) {
                score += 300
            }
            val candYearInt = candidate.releaseYear.trim().take(4).toIntOrNull()
                ?: TmdbApiClient.cleanSearchTitle(candidate.name).second?.toIntOrNull()
            if (targetYearInt != null && candYearInt != null) {
                val diff = abs(targetYearInt - candYearInt)
                score += when {
                    diff == 0 -> 200
                    diff == 1 -> 120
                    diff >= 4 -> -250
                    else -> 0
                }
            }
            if (!candidate.posterUrl.isNullOrBlank()) score += 20

            if (score > bestScore) {
                bestScore = score
                bestItem = candidate
            }
        }
        return bestItem
    }

    /**
     * Ranks local IPTV library items related to [source] by shared genres, same category,
     * same media type, release year proximity, and rating.
     */
    fun rankLocalRelated(
        source: VodItemEntity,
        sourceGenres: List<String>,
        candidates: List<VodItemEntity>,
        alreadyIncludedIds: Set<Long> = emptySet(),
        limit: Int = 14
    ): List<VodItemEntity> {
        val sourceNorm = normalizeTitle(source.name)
        val sourceYear = source.releaseYear.trim().take(4).toIntOrNull()
        val genreTokens = (sourceGenres + source.genre.split(",", "/", "|"))
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.length >= 3 }
            .toSet()

        val seenNorms = HashSet<String>().apply { if (sourceNorm.isNotBlank()) add(sourceNorm) }

        return candidates
            .asSequence()
            .filter { it.id != source.id && it.id !in alreadyIncludedIds }
            .mapNotNull { cand ->
                val candNorm = normalizeTitle(cand.name)
                if (candNorm.isBlank() || candNorm == sourceNorm) return@mapNotNull null

                var score = 0
                if (cand.vodType == source.vodType) score += 25
                if (cand.categoryName.isNotBlank() && cand.categoryName.equals(source.categoryName, ignoreCase = true)) {
                    score += 35
                }

                if (genreTokens.isNotEmpty() && cand.genre.isNotBlank()) {
                    val candGenres = cand.genre.split(",", "/", "|")
                        .map { it.trim().lowercase(Locale.US) }
                        .filter { it.length >= 3 }
                    val overlap = candGenres.count { it in genreTokens }
                    score += overlap * 45
                }

                val candYear = cand.releaseYear.trim().take(4).toIntOrNull()
                if (sourceYear != null && candYear != null) {
                    val diff = abs(sourceYear - candYear)
                    if (diff <= 3) score += 15 else if (diff <= 7) score += 8
                }

                val ratingVal = cand.rating.toDoubleOrNull() ?: 0.0
                score += (ratingVal * 2.0).toInt()
                if (!cand.posterUrl.isNullOrBlank()) score += 10

                cand to score
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .filter { seenNorms.add(normalizeTitle(it.name)) }
            .take(limit)
            .toList()
    }

    /**
     * Combines TMDB actor credits with matched IPTV library items and sorts cleanly into
     * Movies and Shows (playable in-library titles first, then popularity/release year).
     */
    fun buildLinkedFilmography(
        actor: VodCastMember,
        tmdbFilmography: ActorFilmography?,
        libraryMatchesByTitle: Map<String, List<VodItemEntity>>,
        localFallbackItems: List<VodItemEntity> = emptyList()
    ): LinkedActorFilmography {
        val movies = mutableListOf<LinkedVodCredit>()
        val shows = mutableListOf<LinkedVodCredit>()
        val seenMovieKeys = HashSet<String>()
        val seenShowKeys = HashSet<String>()

        fun processCredits(credits: List<ActorCreditItem>, targetList: MutableList<LinkedVodCredit>, seenKeys: HashSet<String>) {
            for (credit in credits) {
                val norm = normalizeTitle(credit.title)
                if (norm.isBlank() || !seenKeys.add(norm)) continue
                val pool = libraryMatchesByTitle[norm].orEmpty()
                val matched = matchLibraryItem(
                    targetTitle = credit.title,
                    targetYear = credit.releaseYear,
                    targetType = credit.vodType,
                    candidates = pool
                )
                targetList.add(
                    LinkedVodCredit(
                        title = credit.title,
                        vodType = credit.vodType,
                        character = credit.character,
                        releaseYear = credit.releaseYear.ifBlank { matched?.releaseYear.orEmpty() },
                        rating = credit.rating.ifBlank { matched?.rating.orEmpty() },
                        posterUrl = credit.posterUrl ?: matched?.posterUrl,
                        popularity = credit.popularity,
                        matchedItem = matched
                    )
                )
            }
        }

        if (tmdbFilmography != null) {
            processCredits(tmdbFilmography.movies, movies, seenMovieKeys)
            processCredits(tmdbFilmography.shows, shows, seenShowKeys)
        }

        // Also include local library items mentioning the actor (works even without TMDB key)
        for (item in localFallbackItems) {
            val norm = normalizeTitle(item.name)
            if (norm.isBlank()) continue
            val type = runCatching { VodType.valueOf(item.vodType) }.getOrDefault(VodType.MOVIE)
            val seen = if (type == VodType.MOVIE) seenMovieKeys else seenShowKeys
            val target = if (type == VodType.MOVIE) movies else shows
            if (seen.add(norm)) {
                target.add(
                    LinkedVodCredit(
                        title = TmdbApiClient.cleanSearchTitle(item.name).first.ifBlank { item.name },
                        vodType = type,
                        releaseYear = item.releaseYear,
                        rating = item.rating,
                        posterUrl = item.posterUrl,
                        matchedItem = item
                    )
                )
            }
        }

        val creditOrder = compareByDescending<LinkedVodCredit> { it.matchedItem != null }
            .thenByDescending { it.popularity }
            .thenByDescending { it.releaseYear }
            .thenBy { it.title.lowercase(Locale.US) }

        return LinkedActorFilmography(
            actorName = tmdbFilmography?.name?.ifBlank { actor.name } ?: actor.name,
            profileUrl = tmdbFilmography?.profileUrl ?: actor.profileUrl,
            biography = tmdbFilmography?.biography.orEmpty(),
            knownForDepartment = tmdbFilmography?.knownForDepartment.orEmpty(),
            movies = movies.sortedWith(creditOrder),
            shows = shows.sortedWith(creditOrder),
            isFromTmdb = tmdbFilmography != null
        )
    }
}
