package com.peachystream.iptv

import com.peachystream.iptv.data.backup.AppBackupCodec
import com.peachystream.iptv.data.backup.BackupChannelActivity
import com.peachystream.iptv.data.backup.BackupEpisodeProgress
import com.peachystream.iptv.data.backup.BackupHiddenCategory
import com.peachystream.iptv.data.backup.BackupPlayerSettings
import com.peachystream.iptv.data.backup.BackupProfileBundle
import com.peachystream.iptv.data.backup.BackupSportsPin
import com.peachystream.iptv.data.backup.BackupSportsPreferences
import com.peachystream.iptv.data.backup.BackupVodState
import com.peachystream.iptv.data.backup.PeachyStreamBackup
import com.peachystream.iptv.data.local.LiveSortOrder
import com.peachystream.iptv.data.local.PlayerSettings
import com.peachystream.iptv.data.local.StartupDestinationKeys
import com.peachystream.iptv.data.local.VodSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SortAndBackupTest {

    @Test
    fun sortOrdersResolveValidAndFallbackKeys() {
        assertEquals(LiveSortOrder.NAME_ASC, LiveSortOrder.fromKey("NAME_ASC"))
        assertEquals(LiveSortOrder.RECENTLY_WATCHED, LiveSortOrder.fromKey("RECENTLY_WATCHED"))
        assertEquals(LiveSortOrder.CHANNEL_NUMBER, LiveSortOrder.fromKey("UNKNOWN_KEY"))
        assertEquals(LiveSortOrder.CHANNEL_NUMBER, LiveSortOrder.fromKey(null))

        assertEquals(VodSortOrder.RELEASE_NEWEST, VodSortOrder.fromKey("RELEASE_NEWEST"))
        assertEquals(VodSortOrder.RATING_DESC, VodSortOrder.fromKey("RATING_DESC"))
        assertEquals(VodSortOrder.NAME_ASC, VodSortOrder.fromKey("INVALID"))
        assertEquals(VodSortOrder.NAME_ASC, VodSortOrder.fromKey(null))
    }

    @Test
    fun fullBackupRoundTripsAllAppData() {
        val originalSettings = PlayerSettings(
            autoPipEnabled = false,
            preferredResizeMode = 2,
            preferHardwareDecoder = true,
            defaultUserAgent = "CustomAgent/2.0",
            themeId = "MIDNIGHT_BERRY",
            tmdbApiKey = "tmdb_test_key_123",
            autoSyncPlaylistEnabled = true,
            autoSyncPlaylistIntervalHours = 12,
            autoSyncEpgEnabled = true,
            autoSyncEpgIntervalHours = 6,
            liveViewMode = "GRID",
            skipDbEnabled = true,
            autoSkipSegments = true,
            liveSortOrder = LiveSortOrder.FAVORITES_FIRST.key,
            moviesSortOrder = VodSortOrder.RELEASE_NEWEST.key,
            showsSortOrder = VodSortOrder.RECENTLY_ADDED.key,
            startupDestination = StartupDestinationKeys.SPORTS
        )

        val backup = PeachyStreamBackup(
            formatVersion = 1,
            appVersion = "1.0.13",
            exportedAtMs = 1_767_225_600_000L,
            playerSettings = AppBackupCodec.toBackupSettings(originalSettings),
            sportsPreferences = BackupSportsPreferences(
                hiddenLeagues = listOf("NHL", "MLS"),
                favoriteLeagues = listOf("NFL", "NBA"),
                favoriteTeams = listOf("Los Angeles Lakers", "Atlanta Falcons")
            ),
            profiles = listOf(
                BackupProfileBundle(
                    name = "Living Room",
                    sourceType = "XTREAM",
                    xtreamServerUrl = "http://iptv.example.com:8080",
                    xtreamUsername = "peach_user",
                    xtreamPassword = "secret_password",
                    epgUrl = "http://iptv.example.com:8080/xmltv.php",
                    isActive = true,
                    parentalLockEnabled = true,
                    parentalPinHash = "hash_1234",
                    blockedCategoriesCsv = "Adult,XXX",
                    hiddenCategories = listOf(
                        BackupHiddenCategory("LIVE", "24/7"),
                        BackupHiddenCategory("MOVIE", "Foreign")
                    ),
                    channelActivity = listOf(
                        BackupChannelActivity(
                            streamUrl = "http://iptv.example.com/live/101.ts",
                            name = "ESPN HD",
                            tvgId = "ESPN.us",
                            isFavorite = true,
                            lastWatchedAt = 1_767_220_000_000L
                        )
                    ),
                    vodStates = listOf(
                        BackupVodState(
                            vodType = "MOVIE",
                            streamUrl = "http://iptv.example.com/movie/55.mkv",
                            isFavorite = true,
                            favoritedAt = 1_767_210_000_000L,
                            lastWatchedAt = 1_767_215_000_000L,
                            resumePositionMs = 1_234_000L,
                            durationMs = 7_200_000L
                        )
                    ),
                    episodeProgress = listOf(
                        BackupEpisodeProgress(
                            streamUrl = "http://iptv.example.com/series/88.mkv",
                            episodeStreamId = "ep_88",
                            seasonNumber = 2,
                            episodeNumber = 4,
                            resumePositionMs = 450_000L,
                            durationMs = 2_700_000L,
                            lastWatchedAt = 1_767_219_000_000L
                        )
                    ),
                    sportsPins = listOf(
                        BackupSportsPin(
                            matchKey = "nba_lakers_celtics",
                            channelStreamUrl = "http://iptv.example.com/live/101.ts",
                            channelName = "ESPN HD"
                        )
                    )
                )
            )
        )

        val encoded = AppBackupCodec.encode(backup)
        val decoded = AppBackupCodec.decode(encoded)

        assertEquals(backup, decoded)

        val restoredSettings = AppBackupCodec.fromBackupSettings(decoded.playerSettings)
        assertEquals(originalSettings, restoredSettings)
        assertEquals(1, decoded.profiles.size)
        assertEquals("peach_user", decoded.profiles.first().xtreamUsername)
        assertEquals(2, decoded.profiles.first().hiddenCategories.size)
        assertEquals(1, decoded.profiles.first().channelActivity.size)
        assertEquals(1, decoded.profiles.first().vodStates.size)
        assertEquals(1, decoded.profiles.first().episodeProgress.size)
        assertEquals(1, decoded.profiles.first().sportsPins.size)
    }

    @Test
    fun backupCodecIgnoresUnknownFutureFieldsAndSanitizesSettings() {
        val futureJson = """
            {
              "formatVersion": 2,
              "appVersion": "2.0.0",
              "futureExperimentalFlag": true,
              "playerSettings": {
                "preferredResizeMode": 99,
                "autoSyncPlaylistIntervalHours": 0,
                "liveViewMode": "UNKNOWN_MODE",
                "liveSortOrder": "NOT_A_REAL_SORT",
                "moviesSortOrder": "RATING_DESC",
                "startupDestination": "SEARCH",
                "futureSetting": "ignored"
              },
              "sportsPreferences": {
                "favoriteTeams": ["Boston Celtics"]
              },
              "profiles": []
            }
        """.trimIndent()

        val decoded = AppBackupCodec.decode(futureJson)
        val sanitized = AppBackupCodec.fromBackupSettings(decoded.playerSettings)

        assertEquals(2, decoded.formatVersion)
        assertEquals(2, sanitized.preferredResizeMode)
        assertEquals(1, sanitized.autoSyncPlaylistIntervalHours)
        assertEquals("CARDS", sanitized.liveViewMode)
        assertEquals(LiveSortOrder.CHANNEL_NUMBER.key, sanitized.liveSortOrder)
        assertEquals(VodSortOrder.RATING_DESC.key, sanitized.moviesSortOrder)
        assertEquals(StartupDestinationKeys.HOME, sanitized.startupDestination)
        assertEquals(listOf("Boston Celtics"), decoded.sportsPreferences.favoriteTeams)
    }

    @Test
    fun backupCodecRejectsNonBackupInput() {
        val badResult = runCatching { AppBackupCodec.decode("#EXTM3U\n#EXTINF:-1,ESPN\nhttp://x/1.ts") }
        assertTrue(badResult.isFailure)

        val emptyResult = runCatching { AppBackupCodec.decode("   ") }
        assertTrue(emptyResult.isFailure)

        val badVersion = runCatching {
            AppBackupCodec.decode("""{"formatVersion": 0}""")
        }
        assertFalse(badVersion.isSuccess)
    }
}
