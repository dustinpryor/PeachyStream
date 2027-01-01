package com.peachystream.iptv

import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.ui.components.EpgGridTimelineHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgGridTimelineTest {

    @Test
    fun computeWindowBoundsCoversPastAndFutureAroundAnchor() {
        val nowMs = 1_767_210_900_000L // arbitrary mid-hour timestamp
        val (startMs, endMs) = EpgGridTimelineHelper.computeWindowBounds(nowMs, shiftHours = 0)

        assertTrue(startMs < nowMs)
        assertTrue(endMs > nowMs)
        assertEquals(
            EpgGridTimelineHelper.TOTAL_WINDOW_HOURS * 3600_000L,
            endMs - startMs
        )

        val (earlierStart, earlierEnd) = EpgGridTimelineHelper.computeWindowBounds(nowMs, shiftHours = -12)
        assertEquals(startMs - 12L * 3600_000L, earlierStart)
        assertEquals(endMs - 12L * 3600_000L, earlierEnd)
    }

    @Test
    fun buildTimelineSegmentsClipsBoundariesAndFillsGaps() {
        val windowStart = 1_767_200_000_000L
        val hour = 3600_000L
        val windowEnd = windowStart + 4 * hour

        val programs = listOf(
            // Starts before windowStart, ends at +1h (should be clipped to windowStart)
            EpgProgramEntity(
                id = 1,
                profileId = 1,
                channelTvgId = "espn.us",
                title = "Early Show",
                startTimeMs = windowStart - hour / 2,
                endTimeMs = windowStart + hour
            ),
            // Gap from +1h to +2h
            // Program from +2h to +3.5h
            EpgProgramEntity(
                id = 2,
                profileId = 1,
                channelTvgId = "espn.us",
                title = "Main Event",
                startTimeMs = windowStart + 2 * hour,
                endTimeMs = windowStart + 3 * hour + hour / 2
            ),
            // Program from +3.5h to +5h (should be clipped at windowEnd)
            EpgProgramEntity(
                id = 3,
                profileId = 1,
                channelTvgId = "espn.us",
                title = "Late Night",
                startTimeMs = windowStart + 3 * hour + hour / 2,
                endTimeMs = windowStart + 5 * hour
            )
        )

        val segments = EpgGridTimelineHelper.buildTimelineSegments(programs, windowStart, windowEnd)
        assertEquals(4, segments.size)

        // Segment 0: Early Show clipped to windowStart..windowStart+1h
        assertEquals(windowStart, segments[0].startMs)
        assertEquals(windowStart + hour, segments[0].endMs)
        assertEquals("Early Show", segments[0].program?.title)

        // Segment 1: Gap +1h..+2h
        assertNull(segments[1].program)
        assertEquals(windowStart + hour, segments[1].startMs)
        assertEquals(windowStart + 2 * hour, segments[1].endMs)

        // Segment 2: Main Event +2h..+3.5h
        assertEquals("Main Event", segments[2].program?.title)

        // Segment 3: Late Night clipped to +3.5h..+4h
        assertNotNull(segments[3].program)
        assertEquals("Late Night", segments[3].program?.title)
        assertEquals(windowEnd, segments[3].endMs)
    }

    @Test
    fun buildTimelineSegmentsReturnsSingleGapWhenNoPrograms() {
        val start = 1_767_200_000_000L
        val end = start + 6 * 3600_000L
        val segments = EpgGridTimelineHelper.buildTimelineSegments(emptyList(), start, end)
        assertEquals(1, segments.size)
        assertNull(segments[0].program)
        assertEquals(start, segments[0].startMs)
        assertEquals(end, segments[0].endMs)
    }
}
