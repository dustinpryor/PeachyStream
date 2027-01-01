package com.peachystream.iptv

import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.player.EpisodeQueueHelper
import com.peachystream.iptv.player.VodResumeHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VodResumeAndNextEpisodeTest {

    @Test
    fun resumeHelperResumesMidStreamAndResetsFinishedOrTinyProgress() {
        // Too early (< 5s) -> start from beginning
        assertEquals(0L, VodResumeHelper.effectiveResumeMs(3_500L, 3_600_000L))
        assertFalse(VodResumeHelper.hasResumableProgress(3_500L, 3_600_000L))

        // Mid-movie -> resume exact timestamp
        assertEquals(1_245_000L, VodResumeHelper.effectiveResumeMs(1_245_000L, 7_200_000L))
        assertTrue(VodResumeHelper.hasResumableProgress(1_245_000L, 7_200_000L))

        // >= 95% watched -> treat as finished, start from beginning
        assertEquals(0L, VodResumeHelper.effectiveResumeMs(3_450_000L, 3_600_000L))
        // Within final 15 seconds -> treat as finished
        assertEquals(0L, VodResumeHelper.effectiveResumeMs(2_690_000L, 2_700_000L))

        // Unknown duration -> still resumes if >= 5s
        assertEquals(420_000L, VodResumeHelper.effectiveResumeMs(420_000L, 0L))
        assertEquals("07:00", VodResumeHelper.formatTimestamp(420_000L))
        assertEquals("1:05:30", VodResumeHelper.formatTimestamp(3_930_000L))
    }

    @Test
    fun episodeQueueFindsNextWithinSeasonAndAcrossSeasonsWithoutJumpingIntoSpecials() {
        val eps = listOf(
            ep(id = 10, season = 0, number = 1, title = "Making Of Special"),
            ep(id = 3, season = 2, number = 1, title = "Season 2 Premiere"),
            ep(id = 2, season = 1, number = 2, title = "Season 1 Finale"),
            ep(id = 1, season = 1, number = 1, title = "Pilot"),
            ep(id = 4, season = 2, number = 2, title = "Season 2 Episode 2")
        )

        // S01E01 -> S01E02
        val afterPilot = EpisodeQueueHelper.findNextEpisode(eps, currentEpisodeId = 1)
        assertNotNull(afterPilot)
        assertEquals(2L, afterPilot!!.id)

        // S01E02 -> S02E01 (cross-season)
        val afterS1Finale = EpisodeQueueHelper.findNextEpisode(eps, currentEpisodeId = 2)
        assertNotNull(afterS1Finale)
        assertEquals(3L, afterS1Finale!!.id)

        // S02E01 -> S02E02
        val afterS2E1 = EpisodeQueueHelper.findNextEpisode(eps, currentEpisodeId = 3)
        assertNotNull(afterS2E1)
        assertEquals(4L, afterS2E1!!.id)

        // S02E02 (last regular episode) -> should NOT jump into Season 0 Specials
        val afterSeriesFinale = EpisodeQueueHelper.findNextEpisode(eps, currentEpisodeId = 4)
        assertNull(afterSeriesFinale)
    }

    private fun ep(id: Long, season: Int, number: Int, title: String) = SeriesEpisodeEntity(
        id = id,
        profileId = 1L,
        seriesId = 100L,
        episodeStreamId = "ep_$id",
        seasonNumber = season,
        episodeNumber = number,
        title = title,
        streamUrl = "http://example.com/series/$id.mkv"
    )
}
