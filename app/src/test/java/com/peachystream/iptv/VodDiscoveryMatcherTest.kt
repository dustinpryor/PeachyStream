package com.peachystream.iptv

import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.remote.ActorCreditItem
import com.peachystream.iptv.data.remote.ActorFilmography
import com.peachystream.iptv.data.remote.VodCastMember
import com.peachystream.iptv.data.remote.VodDiscoveryMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VodDiscoveryMatcherTest {

    private fun makeVod(
        id: Long,
        name: String,
        type: VodType = VodType.MOVIE,
        category: String = "Sci-Fi",
        genre: String = "Sci-Fi, Adventure",
        year: String = "2024",
        rating: String = "8.2"
    ): VodItemEntity = VodItemEntity(
        id = id,
        profileId = 1L,
        vodType = type.name,
        streamId = id.toString(),
        name = name,
        streamUrl = "http://example.com/$id.mkv",
        posterUrl = "http://example.com/$id.jpg",
        categoryName = category,
        genre = genre,
        releaseYear = year,
        rating = rating
    )

    @Test
    fun normalizeTitle_stripsProviderTagsPunctuationAndYear() {
        assertEquals("dune part two", VodDiscoveryMatcher.normalizeTitle("US | 4K | Dune: Part Two (2024) [HDR]"))
        assertEquals("fast and furious", VodDiscoveryMatcher.normalizeTitle("Fast & Furious"))
    }

    @Test
    fun matchLibraryItem_prefersExactTypeAndYearMatchAndExcludesSelf() {
        val selfItem = makeVod(1L, "Dune (2021)", VodType.MOVIE, year = "2021")
        val wrongType = makeVod(2L, "Dune: Prophecy", VodType.SERIES, year = "2024")
        val rightMovie = makeVod(3L, "US | Dune: Part Two (2024) [4K]", VodType.MOVIE, year = "2024")
        val wrongYear = makeVod(4L, "Dune: Part Two", VodType.MOVIE, year = "1984")

        val matched = VodDiscoveryMatcher.matchLibraryItem(
            targetTitle = "Dune: Part Two",
            targetYear = "2024",
            targetType = VodType.MOVIE,
            candidates = listOf(selfItem, wrongType, wrongYear, rightMovie),
            excludeId = 1L
        )
        assertNotNull(matched)
        assertEquals(3L, matched!!.id)

        val selfExcluded = VodDiscoveryMatcher.matchLibraryItem(
            targetTitle = "Dune",
            targetYear = "2021",
            targetType = VodType.MOVIE,
            candidates = listOf(selfItem),
            excludeId = 1L
        )
        assertNull(selfExcluded)
    }

    @Test
    fun rankLocalRelated_prioritizesSharedGenresAndCategoryAndDeduplicates() {
        val source = makeVod(1L, "Interstellar", VodType.MOVIE, category = "Sci-Fi", genre = "Sci-Fi, Drama", year = "2014")
        val strongMatch = makeVod(2L, "Arrival", VodType.MOVIE, category = "Sci-Fi", genre = "Sci-Fi, Drama", year = "2016", rating = "8.0")
        val duplicateStrong = makeVod(3L, "US | Arrival (2016) [4K]", VodType.MOVIE, category = "Sci-Fi", genre = "Sci-Fi, Drama", year = "2016", rating = "7.5")
        val weakMatch = makeVod(4L, "Funny Movie", VodType.MOVIE, category = "Comedy", genre = "Comedy", year = "1999", rating = "6.0")
        val alreadyIncluded = makeVod(5L, "The Martian", VodType.MOVIE, category = "Sci-Fi", genre = "Sci-Fi, Drama", year = "2015", rating = "8.1")

        val ranked = VodDiscoveryMatcher.rankLocalRelated(
            source = source,
            sourceGenres = listOf("Sci-Fi", "Drama"),
            candidates = listOf(weakMatch, duplicateStrong, strongMatch, alreadyIncluded, source),
            alreadyIncludedIds = setOf(5L),
            limit = 10
        )

        assertEquals(2, ranked.size)
        assertEquals(2L, ranked[0].id)
        assertEquals(4L, ranked[1].id)
    }

    @Test
    fun buildLinkedFilmography_splitsMoviesAndShowsAndPrioritizesInLibraryTitles() {
        val actor = VodCastMember(name = "Pedro Pascal", character = "Joel", personId = 1253360L)
        val tmdb = ActorFilmography(
            personId = 1253360L,
            name = "Pedro Pascal",
            knownForDepartment = "Acting",
            movies = listOf(
                ActorCreditItem(10L, "Gladiator II", VodType.MOVIE, "Marcus Acacius", "2024", "7.0", popularity = 95.0),
                ActorCreditItem(11L, "The Unbearable Weight of Massive Talent", VodType.MOVIE, "Javi", "2022", "7.0", popularity = 50.0)
            ),
            shows = listOf(
                ActorCreditItem(20L, "The Last of Us", VodType.SERIES, "Joel Miller", "2023", "8.7", popularity = 120.0),
                ActorCreditItem(21L, "The Mandalorian", VodType.SERIES, "Din Djarin", "2019", "8.5", popularity = 110.0)
            )
        )

        val localMovie = makeVod(101L, "US | The Unbearable Weight of Massive Talent (2022)", VodType.MOVIE, year = "2022")
        val localShow = makeVod(201L, "The Mandalorian", VodType.SERIES, year = "2019")
        val fallbackShow = makeVod(202L, "Narcos", VodType.SERIES, year = "2015")

        val matches = mapOf(
            VodDiscoveryMatcher.normalizeTitle("The Unbearable Weight of Massive Talent") to listOf(localMovie),
            VodDiscoveryMatcher.normalizeTitle("The Mandalorian") to listOf(localShow)
        )

        val linked = VodDiscoveryMatcher.buildLinkedFilmography(
            actor = actor,
            tmdbFilmography = tmdb,
            libraryMatchesByTitle = matches,
            localFallbackItems = listOf(fallbackShow)
        )

        assertTrue(linked.isFromTmdb)
        assertEquals(2, linked.movies.size)
        // Matched in-library movie should appear first even with lower TMDB popularity
        assertEquals("The Unbearable Weight of Massive Talent", linked.movies[0].title)
        assertEquals(101L, linked.movies[0].matchedItem?.id)
        assertEquals("Gladiator II", linked.movies[1].title)
        assertNull(linked.movies[1].matchedItem)

        // Shows should include matched Mandalorian + local fallback Narcos first, then unmatched The Last of Us
        assertEquals(3, linked.shows.size)
        assertEquals("The Mandalorian", linked.shows[0].title)
        assertEquals(201L, linked.shows[0].matchedItem?.id)
        assertEquals("Narcos", linked.shows[1].title)
        assertEquals(202L, linked.shows[1].matchedItem?.id)
        assertEquals("The Last of Us", linked.shows[2].title)
        assertNull(linked.shows[2].matchedItem)
    }
}
