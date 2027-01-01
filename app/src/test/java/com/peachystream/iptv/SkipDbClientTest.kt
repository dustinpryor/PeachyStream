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
    fun parseSegmentsJsonHandlesAllTypesIgnoresSentinelsAndOutOfRange() {
        val segmentsJson = """
            {
              "imdb_id": "tt0903747",
              "season": 1,
              "episode": 1,
              "segments": {
                "recap": {
                  "start_ms": 0,
                  "end_ms": 0,
                  "match": "exact",
                  "confidence": 1.0
                },
                "intro": {
                  "start_ms": 61000,
                  "end_ms": 91000,
                  "match": "exact",
                  "adjusted": false,
                  "offset_ms": 0,
                  "confidence": 0.94
                },
                "outro": {
                  "start_ms": 2760000,
                  "match": "shifted",
                  "confidence": 0.88
                },
                "preview": {
                  "start_ms": 2700000,
                  "end_ms": 2750000,
                  "match": "out-of-range",
                  "confidence": 0.2
                }
              },
              "intro_length_estimate_ms": 30000
            }
        """.trimIndent()

        val result = client.parseSegmentsJson(segmentsJson, streamDurationMs = 2_820_000L)
        assertNotNull(result)
        result!!
        assertEquals("tt0903747", result.imdbId)
        assertEquals(30_000L, result.introLengthEstimateMs)
        // Recap sentinel (0,0) and preview out-of-range must be excluded; intro & outro kept
        assertEquals(listOf(SkipSegmentType.INTRO, SkipSegmentType.OUTRO), result.segments.map { it.type })

        val intro = result.segments[0]
        assertEquals(61_000L, intro.startMs)
        assertEquals(91_000L, intro.endMs)

        // Outro omitted end_ms -> snapped to streamDurationMs
        val outro = result.segments[1]
        assertEquals(2_760_000L, outro.startMs)
        assertEquals(2_820_000L, outro.endMs)

        // activeSegmentAt checks with 1.5s tail buffer
        assertNull(result.activeSegmentAt(50_000L))
        assertEquals(SkipSegmentType.INTRO, result.activeSegmentAt(65_000L)?.type)
        assertNull(result.activeSegmentAt(90_000L)) // within 1.5s tail buffer of 91s end
        assertEquals(SkipSegmentType.OUTRO, result.activeSegmentAt(2_770_000L)?.type)
    }
}
