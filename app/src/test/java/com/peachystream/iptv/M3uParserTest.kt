package com.peachystream.iptv

import com.peachystream.iptv.data.local.ParentalPinHelper
import com.peachystream.iptv.data.parser.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test
    fun parsesLiveMoviesSeriesAndHeaders() {
        val sampleM3u = """
            #EXTM3U url-tvg="https://example.com/epg.xml.gz"
            #EXTINF:-1 tvg-id="espn.us" tvg-name="ESPN US" tvg-logo="https://img/espn.png" group-title="US Sports" tvg-chno="101",US | ESPN FHD
            #EXTVLCOPT:http-user-agent=CustomAgent/2.0
            #EXTVLCOPT:http-referrer=https://ref.example.com
            https://stream.example.com/live/espn.m3u8

            #EXTINF:-1 group-title="Movies 4K" tvg-logo="https://img/sintel.jpg",Sintel (2010)
            https://stream.example.com/movie/sintel.mp4

            #EXTINF:-1 group-title="Sci-Fi Series",Galactic Odyssey S01E02 The Launch
            https://stream.example.com/series/galactic_s01e02.mkv

            #EXTINF:-1 group-title="Adult 18+",Late Night Channel
            https://stream.example.com/live/adult.m3u8
        """.trimIndent()

        val parsed = M3uParser.parse(sampleM3u)

        assertEquals("https://example.com/epg.xml.gz", parsed.detectedEpgUrl)
        assertEquals(2, parsed.liveChannels.size)
        assertEquals(1, parsed.vodMovies.size)
        assertEquals(1, parsed.vodSeries.size)

        val espn = parsed.liveChannels[0]
        assertEquals("US | ESPN FHD", espn.name)
        assertEquals("espn", espn.normalizedName)
        assertEquals("espn.us", espn.tvgId)
        assertEquals(101, espn.channelNumber)
        assertEquals("CustomAgent/2.0", espn.userAgent)
        assertEquals("https://ref.example.com", espn.referrer)
        assertFalse(espn.isAdult)

        val adultCh = parsed.liveChannels[1]
        assertTrue(adultCh.isAdult)

        val movie = parsed.vodMovies[0]
        assertEquals("Sintel (2010)", movie.name)
        assertEquals("2010", movie.releaseYear)
        assertEquals("mp4", movie.containerExtension)

        val ep = parsed.vodSeries[0]
        assertEquals("Galactic Odyssey", ep.seriesName)
        assertEquals(1, ep.seasonNumber)
        assertEquals(2, ep.episodeNumber)
        assertTrue(ep.episodeTitle.contains("S01E02"))
    }

    @Test
    fun parentalPinHashingVerifiesCorrectly() {
        val hash = ParentalPinHelper.hashPin("2580")
        assertTrue(ParentalPinHelper.verifyPin("2580", hash))
        assertFalse(ParentalPinHelper.verifyPin("0000", hash))
        assertFalse(ParentalPinHelper.verifyPin("2580", null))
    }

    @Test
    fun parsesAlternativeSeriesFormatsAndTvShowGroups() {
        val sample = """
            #EXTM3U
            #EXTINF:-1 group-title="US | TV Shows",Severance Season 1 Episode 3
            https://cdn.example.com/vod/1001.mp4
            #EXTINF:-1 group-title="Drama",The Bear 2x04
            https://cdn.example.com/vod/1002.mkv
            #EXTINF:-1 group-title="Netflix Series",Dark
            https://cdn.example.com/vod/1003.mp4
        """.trimIndent()

        val parsed = M3uParser.parse(sample)
        assertEquals(0, parsed.vodMovies.size)
        assertEquals(3, parsed.vodSeries.size)
        assertEquals("Severance", parsed.vodSeries[0].seriesName)
        assertEquals(1, parsed.vodSeries[0].seasonNumber)
        assertEquals(3, parsed.vodSeries[0].episodeNumber)
        assertEquals("The Bear", parsed.vodSeries[1].seriesName)
        assertEquals(2, parsed.vodSeries[1].seasonNumber)
        assertEquals(4, parsed.vodSeries[1].episodeNumber)
        assertEquals("Dark", parsed.vodSeries[2].seriesName)
    }
}
