package com.peachystream.iptv

import com.peachystream.iptv.data.catchup.CatchupProgram
import com.peachystream.iptv.data.catchup.CatchupUrlBuilder
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.PlaylistProfileEntity
import com.peachystream.iptv.data.local.PlaylistSourceType
import com.peachystream.iptv.data.parser.M3uParser
import com.peachystream.iptv.data.remote.XtreamApiClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatchupSupportTest {

    @Test
    fun xtreamCatchupUrlUsesServerStartTimestampAndFallback() {
        val profile = PlaylistProfileEntity(
            id = 1L,
            name = "My Xtream",
            sourceType = PlaylistSourceType.XTREAM.name,
            xtreamServerUrl = "http://tv.example.com:8080/",
            xtreamUsername = "alice",
            xtreamPassword = "secret"
        )
        val channel = ChannelEntity(
            id = 10L,
            profileId = 1L,
            streamId = "4567",
            name = "ESPN HD",
            normalizedName = "espn",
            streamUrl = "http://tv.example.com:8080/live/alice/secret/4567.m3u8",
            catchupDays = 7,
            catchupType = "xc"
        )
        val startMs = 1_767_204_000_000L // 2025-12-31 18:00:00 UTC
        val endMs = startMs + 90 * 60_000L
        val program = CatchupProgram(
            id = "1",
            title = "SportsCenter",
            startTimeMs = startMs,
            endTimeMs = endMs,
            serverStartRaw = "2025-12-31 13:00:00"
        )

        val req = CatchupUrlBuilder.buildPlaybackRequest(channel, profile, program, nowMs = endMs + 60_000L)
        assertNotNull(req)
        assertEquals(
            "http://tv.example.com:8080/timeshift/alice/secret/90/2025-12-31:13-00/4567.ts",
            req!!.primaryUrl
        )
        assertEquals(
            "http://tv.example.com:8080/timeshift/alice/secret/90/2025-12-31:13-00/4567.m3u8",
            req.fallbackUrl
        )
    }

    @Test
    fun m3uParserExtractsCatchupTagsAndRejectsDisabled() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="espn.us" catchup="default" catchup-days="5" catchup-source="http://cdn.test/ch1/archive-{utc}-{duration}.m3u8",ESPN
            http://cdn.test/ch1/live.m3u8
            #EXTINF:-1 tvg-id="nbc.us" tvg-rec="3",NBC
            http://cdn.test/ch2/live.m3u8
            #EXTINF:-1 tvg-id="cnn.us" catchup="flussonic" catchup-days="4",CNN
            http://cdn.test/ch3/index.m3u8
            #EXTINF:-1 tvg-id="fox.us" catchup="none" catchup-days="7",FOX
            http://cdn.test/ch4/live.m3u8
            #EXTINF:-1 tvg-id="cbs.us",CBS
            http://cdn.test/ch5/live.m3u8
        """.trimIndent()

        val parsed = M3uParser.parse(m3u)
        assertEquals(5, parsed.liveChannels.size)

        val espn = parsed.liveChannels[0]
        assertEquals(5, espn.catchupDays)
        assertEquals("default", espn.catchupType)
        assertEquals("http://cdn.test/ch1/archive-{utc}-{duration}.m3u8", espn.catchupSource)

        val nbc = parsed.liveChannels[1]
        assertEquals(3, nbc.catchupDays)
        assertEquals("shift", nbc.catchupType)

        val cnn = parsed.liveChannels[2]
        assertEquals(4, cnn.catchupDays)
        assertEquals("flussonic", cnn.catchupType)

        val fox = parsed.liveChannels[3]
        assertEquals(0, fox.catchupDays)
        assertEquals("", fox.catchupType)

        val cbs = parsed.liveChannels[4]
        assertEquals(0, cbs.catchupDays)
    }

    @Test
    fun m3uCatchupModesBuildExpectedUrls() {
        val startMs = 1_767_204_000_000L
        val endMs = startMs + 3600_000L
        val nowMs = endMs + 1800_000L
        val prog = CatchupProgram(id = "p1", title = "News", startTimeMs = startMs, endTimeMs = endMs)

        // default with catchup-source template
        val defaultCh = ChannelEntity(
            profileId = 1L,
            name = "ESPN",
            normalizedName = "espn",
            streamUrl = "http://cdn.test/ch1/live.m3u8",
            catchupDays = 5,
            catchupType = "default",
            catchupSource = "http://cdn.test/ch1/archive-{utc}-{duration}.m3u8"
        )
        val defaultReq = CatchupUrlBuilder.buildPlaybackRequest(defaultCh, null, prog, nowMs)
        assertEquals("http://cdn.test/ch1/archive-1767204000-3600.m3u8", defaultReq?.primaryUrl)

        // append mode
        val appendCh = defaultCh.copy(
            streamUrl = "http://cdn.test/live?token=abc",
            catchupType = "append",
            catchupSource = "?utc={utc}&lutc={lutc}"
        )
        val appendReq = CatchupUrlBuilder.buildPlaybackRequest(appendCh, null, prog, nowMs)
        assertEquals("http://cdn.test/live?token=abc&utc=1767204000&lutc=${nowMs / 1000L}", appendReq?.primaryUrl)

        // flussonic mode
        val flussonicCh = defaultCh.copy(
            streamUrl = "http://cdn.test/ch3/index.m3u8?token=xyz",
            catchupType = "flussonic",
            catchupSource = ""
        )
        val flussonicReq = CatchupUrlBuilder.buildPlaybackRequest(flussonicCh, null, prog, nowMs)
        assertEquals("http://cdn.test/ch3/archive-1767204000-3600.m3u8?token=xyz", flussonicReq?.primaryUrl)
        assertEquals("http://cdn.test/ch3/timeshift_abs-1767204000.m3u8?token=xyz", flussonicReq?.fallbackUrl)

        // channel without catchup returns null
        val noCatchupCh = defaultCh.copy(catchupDays = 0)
        assertNull(CatchupUrlBuilder.buildPlaybackRequest(noCatchupCh, null, prog, nowMs))
    }

    @Test
    fun xtreamSimpleDataTableDecodesBase64AndFiltersArchive() {
        val client = XtreamApiClient(OkHttpClient())
        val nowSec = 1_767_210_000L
        val nowMs = nowSec * 1000L
        // "Evening News" in Base64 = "RXZlbmluZyBOZXdz", "Live report" = "TGl2ZSByZXBvcnQ="
        val jsonText = """
            [
              {
                "id": "101",
                "title": "RXZlbmluZyBOZXdz",
                "description": "TGl2ZSByZXBvcnQ=",
                "start": "2025-12-31 18:00:00",
                "end": "2025-12-31 19:00:00",
                "start_timestamp": "${nowSec - 7200}",
                "stop_timestamp": "${nowSec - 3600}",
                "has_archive": 1,
                "now_playing": 0
              },
              {
                "id": "102",
                "title": "No Archive Show",
                "description": "",
                "start": "2025-12-31 17:00:00",
                "end": "2025-12-31 18:00:00",
                "start_timestamp": "${nowSec - 10800}",
                "stop_timestamp": "${nowSec - 7200}",
                "has_archive": 0,
                "now_playing": 0
              },
              {
                "id": "103",
                "title": "Current Live Game",
                "description": "",
                "start": "2025-12-31 19:30:00",
                "end": "2025-12-31 20:30:00",
                "start_timestamp": "${nowSec - 1800}",
                "stop_timestamp": "${nowSec + 1800}",
                "has_archive": 1,
                "now_playing": 1
              },
              {
                "id": "104",
                "title": "Future Show",
                "description": "",
                "start": "2025-12-31 21:00:00",
                "end": "2025-12-31 22:00:00",
                "start_timestamp": "${nowSec + 3600}",
                "stop_timestamp": "${nowSec + 7200}",
                "has_archive": 0,
                "now_playing": 0
              }
            ]
        """.trimIndent()

        val listings = Json.parseToJsonElement(jsonText).jsonArray
        val parsed = client.parseSimpleDataTableListings(listings, catchupDays = 3, nowMs = nowMs)

        assertEquals(2, parsed.size)
        // Sorted descending by startTimeMs: Current Live Game first, then Evening News
        assertEquals("Current Live Game", parsed[0].title)
        assertTrue(parsed[0].isNowPlaying)

        assertEquals("Evening News", parsed[1].title)
        assertEquals("Live report", parsed[1].description)
        assertFalse(parsed[1].isNowPlaying)
        assertEquals("2025-12-31 18:00:00", parsed[1].serverStartRaw)
    }

    @Test
    fun hourlyFallbackGeneratesPastSlotsForCatchupWindow() {
        val nowMs = 1_767_210_000_000L
        val slots = CatchupUrlBuilder.buildHourlyFallbackSlots(catchupDays = 2, nowMs = nowMs)
        assertTrue(slots.size >= 48)
        assertTrue(slots.all { it.isSyntheticSlot })
        assertTrue(slots.all { it.startTimeMs <= nowMs })
    }
}
