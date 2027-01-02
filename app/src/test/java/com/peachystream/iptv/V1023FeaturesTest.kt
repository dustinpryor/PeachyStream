package com.peachystream.iptv

import com.peachystream.iptv.data.backup.AppBackupCodec
import com.peachystream.iptv.data.backup.BackupChannelActivity
import com.peachystream.iptv.data.backup.BackupPlayerSettings
import com.peachystream.iptv.data.backup.BackupProfileBundle
import com.peachystream.iptv.data.backup.BackupSportsPreferences
import com.peachystream.iptv.data.backup.PeachyStreamBackup
import com.peachystream.iptv.data.local.PlayerSettings
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.remote.StreamingJsonArrayParser
import com.peachystream.iptv.data.remote.XtreamApiClient
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportsFeedClient
import com.peachystream.iptv.data.sports.SportsLeague
import com.peachystream.iptv.data.sports.espnEventId
import com.peachystream.iptv.data.vod.VodTitleGrouper
import com.peachystream.iptv.ui.components.EpgGridTimelineHelper
import com.peachystream.iptv.ui.components.FavoriteOrderHelper
import com.peachystream.iptv.ui.components.LiveTvBackAction
import com.peachystream.iptv.ui.components.TvRemoteKeyPolicy
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

class V1023FeaturesTest {

    @Test
    fun xtreamStreamingUserInfoExtractionStopsBeforeHugeTrailingPayload() {
        val prefix = """{"user_info":{"username":"demo","status":"Active","auth":1,"exp_date":"1893456000"},"server_info":{"url":"tv.example.com"},"available_channels":["""
        val hugeChunk = """{"num":1,"name":"Channel Name","stream_id":12345},""".toByteArray(Charsets.UTF_8)
        val prefixBytes = prefix.toByteArray(Charsets.UTF_8)

        // Simulate a 300 MB response stream: streaming parser must finish after reading < 4 KB!
        var totalBytesRead = 0L
        val giantStream = object : InputStream() {
            var pos = 0L
            val totalSize = 300L * 1024L * 1024L
            override fun read(): Int {
                if (pos >= totalSize) return -1
                val b = if (pos < prefixBytes.size) {
                    prefixBytes[pos.toInt()].toInt() and 0xFF
                } else {
                    hugeChunk[((pos - prefixBytes.size) % hugeChunk.size).toInt()].toInt() and 0xFF
                }
                pos++
                totalBytesRead++
                return b
            }
        }

        val userInfo = StreamingJsonArrayParser.extractNamedFlatObject(giantStream, "user_info")
        assertNotNull(userInfo)
        assertEquals("demo", userInfo?.get("username"))
        assertEquals("Active", userInfo?.get("status"))
        assertEquals("1", userInfo?.get("auth"))
        assertTrue("Expected parser to stop immediately after user_info, read $totalBytesRead bytes", totalBytesRead < 16_384L)
    }

    @Test
    fun xtreamNormalizeServerUrlStripsAccidentalPhpEndpointsAndQueryStrings() {
        val client = XtreamApiClient(OkHttpClient())
        assertEquals(
            "http://iptv.example.com:8080",
            client.normalizeServerUrl("http://iptv.example.com:8080/get.php?username=foo&password=bar&type=m3u_plus")
        )
        assertEquals(
            "https://myhost.tv",
            client.normalizeServerUrl("https://myhost.tv/player_api.php?username=u&password=p")
        )
        assertEquals(
            "http://panel.test:25461",
            client.normalizeServerUrl("panel.test:25461/panel_api.php/")
        )
        assertEquals(
            "http://epg.test",
            client.normalizeServerUrl("http://epg.test/xmltv.php")
        )
    }

    @Test
    fun epgStickyTitleStartPaddingKeepsOngoingProgramTitlesVisible() {
        // Program started before visible left edge -> cell starts at 0dp, scroll offset is 150dp, width is 300dp
        val shifted = EpgGridTimelineHelper.computeStickyTitleStartPaddingDp(
            segStartDp = 0f,
            segWidthDp = 300f,
            scrollOffsetDp = 150f,
            minVisibleContentDp = 88f
        )
        assertEquals(150f, shifted, 0.01f)

        // Program starts inside viewport -> no extra shift
        val unshifted = EpgGridTimelineHelper.computeStickyTitleStartPaddingDp(
            segStartDp = 200f,
            segWidthDp = 180f,
            scrollOffsetDp = 150f,
            minVisibleContentDp = 88f
        )
        assertEquals(0f, unshifted, 0.01f)

        // Program almost scrolled off -> clamps cleanly to leave minVisibleContentDp inside cell
        val clamped = EpgGridTimelineHelper.computeStickyTitleStartPaddingDp(
            segStartDp = 0f,
            segWidthDp = 120f,
            scrollOffsetDp = 110f,
            minVisibleContentDp = 88f
        )
        assertEquals(32f, clamped, 0.01f)
    }

    @Test
    fun tvLiveBackPolicyWithCollapsibleDrawer() {
        // Drawer hidden on TV -> Back reveals Categories drawer
        assertEquals(
            LiveTvBackAction.FOCUS_CATEGORIES,
            TvRemoteKeyPolicy.resolveLiveTvBackActionWithDrawer(
                isTv = true,
                categoriesVisible = false,
                isGuideFocused = true,
                isCategoriesFocused = false,
                hasMainMenuRail = true
            )
        )
        // Drawer visible on TV -> Back jumps to Main Menu rail
        assertEquals(
            LiveTvBackAction.FOCUS_MAIN_MENU,
            TvRemoteKeyPolicy.resolveLiveTvBackActionWithDrawer(
                isTv = true,
                categoriesVisible = true,
                isGuideFocused = false,
                isCategoriesFocused = true,
                hasMainMenuRail = true
            )
        )
        // Phone/tablet -> pass through
        assertEquals(
            LiveTvBackAction.PASS_THROUGH,
            TvRemoteKeyPolicy.resolveLiveTvBackActionWithDrawer(
                isTv = false,
                categoriesVisible = false,
                isGuideFocused = true,
                isCategoriesFocused = false,
                hasMainMenuRail = false
            )
        )
    }

    @Test
    fun favoriteOrderHelperAndBackupRoundTripPreserveOrderAndChannelNumberSetting() {
        val moved = FavoriteOrderHelper.moveItem(listOf(10L, 20L, 30L, 40L), 2, 0)
        assertEquals(listOf(30L, 10L, 20L, 40L), moved)

        // Default PlayerSettings has autoPipEnabled = false and showChannelNumbers = true
        val defaults = PlayerSettings()
        assertFalse(defaults.autoPipEnabled)
        assertTrue(defaults.showChannelNumbers)

        val customSettings = defaults.copy(autoPipEnabled = true, showChannelNumbers = false)
        val backup = PeachyStreamBackup(
            appVersion = "1.0.23",
            exportedAtMs = 1_700_000_000_000L,
            playerSettings = AppBackupCodec.toBackupSettings(customSettings),
            sportsPreferences = BackupSportsPreferences(),
            profiles = listOf(
                BackupProfileBundle(
                    name = "Main",
                    sourceType = "XTREAM",
                    channelActivity = listOf(
                        BackupChannelActivity(
                            streamUrl = "http://tv.test/1.ts",
                            name = "ESPN",
                            isFavorite = true,
                            favoriteOrder = 3
                        )
                    )
                )
            )
        )

        val decoded = AppBackupCodec.decode(AppBackupCodec.encode(backup))
        val restored = AppBackupCodec.fromBackupSettings(decoded.playerSettings)
        assertTrue(restored.autoPipEnabled)
        assertFalse(restored.showChannelNumbers)
        assertEquals(3, decoded.profiles.first().channelActivity.first().favoriteOrder)
    }

    @Test
    fun vodTitleGrouperCombinesFormatsPreservesRemakesAndRanksQuality() {
        fun vod(id: Long, name: String, cat: String, year: String = "", type: VodType = VodType.MOVIE, url: String = "http://s/$id.mkv") =
            VodItemEntity(
                id = id,
                profileId = 1L,
                name = name,
                vodType = type.name,
                categoryName = cat,
                streamUrl = url,
                releaseYear = year
            )

        val items = listOf(
            vod(1, "CAM | Dune: Part Two (2024)", "New Releases"),
            vod(2, "US | 4K - Dune: Part Two (2024) HDR HEVC", "4K Movies"),
            vod(3, "EN - Dune: Part Two [1080p FHD] (2024)", "Action Movies"),
            vod(4, "Dune (1984)", "Sci-Fi Classics", year = "1984"),
            vod(5, "Dune (2021) 4K", "4K Movies", year = "2021"),
            vod(6, "Dune: Part Two", "TV Mini-Series", year = "2024", type = VodType.SERIES)
        )

        val groups = VodTitleGrouper.groupItems(items)
        // Expected 4 groups: Dune: Part Two (MOVIE, 3 variants), Dune (1984), Dune (2021), Dune: Part Two (SERIES)
        assertEquals(4, groups.size)

        val dune2Movie = groups.first { it.primaryItem.vodType == VodType.MOVIE.name && it.displayTitle.contains("Part Two") }
        assertEquals(3, dune2Movie.variantCount)
        assertEquals("4K UHD", dune2Movie.variants[0].qualityBadge)
        assertEquals("1080p FHD", dune2Movie.variants[1].qualityBadge)
        assertEquals("CAM / TS", dune2Movie.variants[2].qualityBadge)

        val dune1984 = groups.firstOrNull { it.primaryItem.releaseYear == "1984" }
        val dune2021 = groups.firstOrNull { it.primaryItem.releaseYear == "2021" }
        assertNotNull("Remake 1984 should stay separate from 2021", dune1984)
        assertNotNull("Remake 2021 should stay separate from 1984", dune2021)
    }

    @Test
    fun sportsFeedClientParsesEspnSummaryStatsAndLeagueStandings() {
        val client = SportsFeedClient(OkHttpClient())
        val game = SportGame(
            id = "NBA_401705001",
            league = SportsLeague.NBA,
            title = "Lakers at Celtics",
            awayTeam = "Lakers",
            homeTeam = "Celtics",
            awayAbbr = "LAL",
            homeAbbr = "BOS",
            awayScore = "108",
            homeScore = "112",
            status = GameStatus.FINAL,
            statusDetail = "Final",
            startTimeMs = 1_700_000_000_000L
        )
        assertEquals("401705001", game.espnEventId())

        val summaryJson = """
            {
              "header": {
                "competitions": [{
                  "competitors": [
                    {
                      "homeAway": "home",
                      "record": [{"type": "total", "summary": "45-12"}],
                      "linescores": [{"displayValue": "28"}, {"displayValue": "30"}, {"displayValue": "26"}, {"displayValue": "28"}]
                    },
                    {
                      "homeAway": "away",
                      "record": [{"type": "total", "summary": "36-21"}],
                      "linescores": [{"displayValue": "25"}, {"displayValue": "29"}, {"displayValue": "24"}, {"displayValue": "30"}]
                    }
                  ]
                }]
              },
              "gameInfo": {
                "venue": {"fullName": "TD Garden"},
                "attendance": 19156
              },
              "boxscore": {
                "teams": [
                  {
                    "homeAway": "away",
                    "team": {"abbreviation": "LAL"},
                    "statistics": [
                      {"name": "fieldGoalPct", "label": "FG%", "displayValue": "47.2%"},
                      {"name": "totalRebounds", "label": "Rebounds", "displayValue": "44"}
                    ]
                  },
                  {
                    "homeAway": "home",
                    "team": {"abbreviation": "BOS"},
                    "statistics": [
                      {"name": "fieldGoalPct", "label": "FG%", "displayValue": "51.5%"},
                      {"name": "totalRebounds", "label": "Rebounds", "displayValue": "48"}
                    ]
                  }
                ]
              },
              "leaders": [
                {
                  "team": {"abbreviation": "BOS"},
                  "leaders": [
                    {
                      "displayName": "Points",
                      "leaders": [{
                        "displayValue": "34 PTS",
                        "athlete": {"shortName": "J. Tatum"}
                      }]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val details = client.parseEspnSummaryJson(summaryJson, game)
        assertEquals("36-21", details.awayRecord)
        assertEquals("45-12", details.homeRecord)
        assertEquals("TD Garden", details.venue)
        assertEquals("19,156", details.attendance)
        assertEquals(listOf("Q1", "Q2", "Q3", "Q4"), details.lineScore?.periodLabels)
        assertEquals(2, details.teamStats.size)
        assertEquals("47.2%", details.teamStats[0].awayDisplay)
        assertEquals("51.5%", details.teamStats[0].homeDisplay)
        assertEquals(1, details.leaders.size)
        assertEquals("J. Tatum", details.leaders[0].playerName)

        val standingsJson = """
            {
              "children": [
                {
                  "name": "Eastern Conference",
                  "standings": {
                    "entries": [
                      {
                        "team": {"shortDisplayName": "Celtics", "abbreviation": "BOS"},
                        "stats": [
                          {"name": "playoffSeed", "displayValue": "1"},
                          {"name": "wins", "displayValue": "45"},
                          {"name": "losses", "displayValue": "12"},
                          {"name": "winPercent", "displayValue": ".789"},
                          {"name": "gamesBehind", "displayValue": "-"},
                          {"name": "streak", "displayValue": "W4"}
                        ]
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val standings = client.parseEspnStandingsJson(standingsJson, SportsLeague.NBA)
        assertEquals(1, standings.size)
        assertEquals("Eastern Conference", standings[0].name)
        assertEquals("BOS", standings[0].rows[0].teamAbbr)
        assertEquals("45", standings[0].rows[0].wins)
        assertEquals(".789", standings[0].rows[0].pctOrPts)
        assertEquals("W4", standings[0].rows[0].streak)
    }
}
