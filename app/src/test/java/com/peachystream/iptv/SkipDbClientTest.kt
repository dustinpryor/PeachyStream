package com.peachystream.iptv

import com.peachystream.iptv.data.remote.SkipDbClient
import com.peachystream.iptv.data.remote.SkipSegmentType
import com.peachystream.iptv.data.remote.TmdbApiClient
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SkipDbClientTest {

    private val client = SkipDbClient(OkHttpClient(), TmdbApiClient(OkHttpClient()))

    @Test
    fun parseBestImdbIdFromSearchJsonMatchesLocalEntriesByTitleTypeAndYear() {
        val searchJson = """
            {
              "query": "Breaking Bad",
              "provider": "tmdb",
              "results": [
                {
                  "tmdbId": 1396,
                  "imdbId": null,
                  "mediaType": "series",
                  "name": "Breaking Bad",
                  "year": 2008
                }
              ],
              "local": [
                {
                  "imdb_id": "tt9999999",
                  "name": "Breaking Bad Movie",
                  "year": 2019,
                  "mediaType": "movie"
                },
                {
                  "imdb_id": "tt0903747",
                  "name": "Breaking Bad",
                  "year": 2008,
                  "mediaType": "series"
                }
              ]
            }
        """.trimIndent()

        assertEquals(
            "tt0903747",
            client.parseBestImdbIdFromSearchJson(
                rawJson = searchJson,
                expectedTitle = "Breaking Bad",
                expectedYear = 2008,
                isSeries = true
            )
        )
    }

    @Test
    fun parseBestImdbIdFromImdbSuggestionJsonPrefersSeriesAndUsesRankTiebreaker() {
        val suggestionJson = """
            {
              "d": [
                { "id": "tt0386676", "l": "The Office", "qid": "tvSeries", "rank": 186, "y": 2005 },
                { "id": "tt0290978", "l": "The Office", "qid": "tvSeries", "rank": 2899, "y": 2001 },
                { "id": "tt31187479", "l": "The Office Movers", "qid": "tvSeries", "rank": 11375, "y": 2024 },
                { "id": "tt34231110", "l": "The Office", "qid": "tvSeries", "rank": 22953, "y": 2026 }
              ]
            }
        """.trimIndent()

        // Without year hint, rank tiebreaker picks The Office (US, 2005)
        assertEquals(
            "tt0386676",
            client.parseBestImdbIdFromImdbSuggestionJson(
                rawJson = suggestionJson,
                expectedTitle = "The Office",
                expectedYear = null,
                isSeries = true
            )
        )

        // With explicit year 2001, picks The Office (UK, 2001)
        assertEquals(
            "tt0290978",
            client.parseBestImdbIdFromImdbSuggestionJson(
                rawJson = suggestionJson,
                expectedTitle = "The Office",
                expectedYear = 2001,
                isSeries = true
            )
        )
    }

    @Test
    fun parseBestImdbIdFromImdbSuggestionJsonMatchesMovies() {
        val duneJson = """
            {
              "d": [
                { "id": "tt15239678", "l": "Dune: Part Two", "qid": "movie", "rank": 18, "y": 2024 },
                { "id": "tt31378509", "l": "Dune: Part Three", "qid": "movie", "rank": 5, "y": 2026 },
                { "id": "tt36164079", "l": "Dune: Part Two", "qid": "short", "rank": 121688, "y": 2024 }
              ]
            }
        """.trimIndent()

        assertEquals(
            "tt15239678",
            client.parseBestImdbIdFromImdbSuggestionJson(
                rawJson = duneJson,
                expectedTitle = "Dune: Part Two",
                expectedYear = 2024,
                isSeries = false
            )
        )

        val inceptionJson = """
            {
              "d": [
                { "id": "tt1375666", "l": "Inception", "qid": "movie", "rank": 120, "y": 2010 },
                { "id": "tt9991111", "l": "Inception", "qid": "tvSeries", "rank": 50000, "y": 2010 }
              ]
            }
        """.trimIndent()

        assertEquals(
            "tt1375666",
            client.parseBestImdbIdFromImdbSuggestionJson(
                rawJson = inceptionJson,
                expectedTitle = "Inception",
                expectedYear = null,
                isSeries = false
            )
        )
    }

    @Test
    fun parseSegmentsJsonKeepsOutOfRangeClampsNegativeStartAndIgnoresSentinelsAndPastEnd() {
        val segmentsJson = """
            {
              "imdb_id": "tt0944947",
              "season": 1,
              "episode": 1,
              "segments": {
                "recap": {
                  "start_ms": -2100,
                  "end_ms": 57300,
                  "match": "shifted",
                  "confidence": 0.9
                },
                "intro": {
                  "start_ms": 229500,
                  "end_ms": 246500,
                  "match": "out-of-range",
                  "adjusted": false,
                  "offset_ms": 0,
                  "confidence": 0.6
                },
                "outro": {
                  "start_ms": 3434000,
                  "match": "shifted",
                  "confidence": 0.88
                },
                "preview": {
                  "start_ms": 3490000,
                  "end_ms": 3520000,
                  "match": "out-of-range",
                  "confidence": 0.2
                }
              },
              "intro_length_estimate_ms": 17000
            }
        """.trimIndent()

        val result = client.parseSegmentsJson(segmentsJson, streamDurationMs = 3_480_000L)
        assertNotNull(result)
        result!!
        assertEquals("tt0944947", result.imdbId)
        assertEquals(17_000L, result.introLengthEstimateMs)
        // Clamped recap, out-of-range intro, and outro kept; preview past stream end excluded
        assertEquals(
            listOf(SkipSegmentType.RECAP, SkipSegmentType.INTRO, SkipSegmentType.OUTRO),
            result.segments.map { it.type }
        )

        val recap = result.segments[0]
        assertEquals(0L, recap.startMs)
        assertEquals(57_300L, recap.endMs)

        val intro = result.segments[1]
        assertEquals(229_500L, intro.startMs)
        assertEquals(246_500L, intro.endMs)
        assertEquals("out-of-range", intro.match)

        // Outro omitted end_ms -> snapped to streamDurationMs
        val outro = result.segments[2]
        assertEquals(3_434_000L, outro.startMs)
        assertEquals(3_480_000L, outro.endMs)

        // activeSegmentAt checks with 1.5s tail buffer
        assertEquals(SkipSegmentType.RECAP, result.activeSegmentAt(0L)?.type)
        assertNull(result.activeSegmentAt(100_000L))
        assertEquals(SkipSegmentType.INTRO, result.activeSegmentAt(235_000L)?.type)
        assertNull(result.activeSegmentAt(245_500L)) // within 1.5s tail buffer of 246.5s end
        assertEquals(SkipSegmentType.OUTRO, result.activeSegmentAt(3_440_000L)?.type)

        // (0, 0) sentinel must still be excluded
        val sentinelJson = """
            {
              "imdb_id": "tt0903747",
              "segments": {
                "recap": { "start_ms": 0, "end_ms": 0, "match": "exact", "confidence": 1.0 }
              }
            }
        """.trimIndent()
        val sentinelResult = client.parseSegmentsJson(sentinelJson, streamDurationMs = 2_820_000L)
        assertNotNull(sentinelResult)
        assertEquals(emptyList<SkipSegmentType>(), sentinelResult!!.segments.map { it.type })
    }

    @Test
    fun parseSegmentsJsonSupportsOpenEndedOutroWhenDurationUnknown() {
        val segmentsJson = """
            {
              "imdb_id": "tt0903747",
              "segments": {
                "outro": {
                  "start_ms": 2760000,
                  "match": "agnostic",
                  "confidence": 0.75
                }
              }
            }
        """.trimIndent()

        val result = client.parseSegmentsJson(segmentsJson, streamDurationMs = 0L)
        assertNotNull(result)
        result!!
        assertEquals(1, result.segments.size)
        val outro = result.segments[0]
        assertEquals(SkipSegmentType.OUTRO, outro.type)
        assertEquals(2_760_000L, outro.startMs)
        assertEquals(Long.MAX_VALUE, outro.endMs)

        assertNull(result.activeSegmentAt(2_750_000L, streamDurationMs = 2_820_000L))
        assertEquals(SkipSegmentType.OUTRO, result.activeSegmentAt(2_770_000L, streamDurationMs = 2_820_000L)?.type)
        assertNull(result.activeSegmentAt(2_819_500L, streamDurationMs = 2_820_000L))
        assertEquals(SkipSegmentType.OUTRO, result.activeSegmentAt(2_770_000L, streamDurationMs = 0L)?.type)
    }

    @Test
    fun tmdbCleanSearchTitleStripsPipeWrappedLeadingPrefixes() {
        assertEquals(
            "Breaking Bad" to "2008",
            TmdbApiClient.cleanSearchTitle("|US| Breaking Bad (2008)")
        )
        assertEquals(
            "Inception" to "2010",
            TmdbApiClient.cleanSearchTitle("|EN| |4K| Inception (2010) [HDR]")
        )
    }
}
