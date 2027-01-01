package com.peachystream.iptv

import com.peachystream.iptv.data.parser.M3uParser
import com.peachystream.iptv.data.parser.ParsedM3uChannel
import com.peachystream.iptv.data.parser.ParsedM3uSeriesEpisode
import com.peachystream.iptv.data.parser.ParsedM3uVod
import com.peachystream.iptv.data.remote.XtreamApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressiveSyncTest {

    @Test
    fun parseStreaming_matchesBatchParseExactly() {
        val m3u = """
            #EXTM3U url-tvg="https://guide.example.com/xmltv.xml"
            #EXTINF:-1 tvg-id="espn.us" tvg-name="ESPN HD" group-title="Sports" catchup="default" catchup-days="5",ESPN HD
            http://stream.example.com/live/espn.m3u8
            #EXTINF:-1 group-title="Movies" tvg-logo="http://img/dune.jpg",Dune: Part Two (2024)
            http://stream.example.com/movie/1234.mkv
            #EXTINF:-1 group-title="Series",The Bear S01E01 System
            http://stream.example.com/series/55.mp4
        """.trimIndent()

        val expected = M3uParser.parse(m3u)

        var streamedEpg: String? = null
        val streamedChannels = mutableListOf<ParsedM3uChannel>()
        val streamedMovies = mutableListOf<ParsedM3uVod>()
        val streamedEpisodes = mutableListOf<ParsedM3uSeriesEpisode>()

        M3uParser.parseStreaming(
            inputStream = m3u.byteInputStream(Charsets.UTF_8),
            onEpgUrl = { if (streamedEpg == null) streamedEpg = it },
            onChannel = { streamedChannels.add(it) },
            onMovie = { streamedMovies.add(it) },
            onSeriesEpisode = { streamedEpisodes.add(it) }
        )

        assertEquals(expected.detectedEpgUrl, streamedEpg)
        assertEquals(expected.liveChannels, streamedChannels)
        assertEquals(expected.vodMovies, streamedMovies)
        assertEquals(expected.vodSeries, streamedEpisodes)
    }

    @Test
    fun parseStreaming_triggersEarlyEntryAfterInitialBatchBeforeRestOfPlaylistFinishes() {
        val totalChannels = 420
        val sb = StringBuilder("#EXTM3U\n")
        for (i in 1..totalChannels) {
            sb.append("#EXTINF:-1 tvg-chno=\"$i\" group-title=\"Live\",Channel $i\n")
            sb.append("http://stream.example.com/live/$i.m3u8\n")
        }

        val threshold = XtreamApiClient.INITIAL_ENTRY_BATCH_SIZE
        val batch = mutableListOf<ParsedM3uChannel>()
        var persistedCount = 0
        var countAtAppEntry = -1

        M3uParser.parseStreaming(
            inputStream = sb.toString().byteInputStream(Charsets.UTF_8),
            onChannel = { ch ->
                batch.add(ch)
                if (batch.size >= threshold && countAtAppEntry == -1) {
                    persistedCount += batch.size
                    batch.clear()
                    countAtAppEntry = persistedCount
                } else if (batch.size >= 500) {
                    persistedCount += batch.size
                    batch.clear()
                }
            }
        )
        if (batch.isNotEmpty()) {
            persistedCount += batch.size
            batch.clear()
        }

        assertEquals(threshold, countAtAppEntry)
        assertTrue(countAtAppEntry < totalChannels)
        assertEquals(totalChannels, persistedCount)
    }
}
