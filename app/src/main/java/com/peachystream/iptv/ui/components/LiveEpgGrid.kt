package com.peachystream.iptv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.peachystream.iptv.data.catchup.CatchupProgram
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class EpgTimelineSegment(
    val startMs: Long,
    val endMs: Long,
    val program: EpgProgramEntity? // null represents a gap with no EPG metadata
) {
    val durationMinutes: Float get() = ((endMs - startMs).coerceAtLeast(60_000L) / 60_000f)
}

object EpgGridTimelineHelper {
    const val SLOT_MS = 30L * 60_000L
    const val WINDOW_HOURS_BACK = 12
    const val WINDOW_HOURS_FORWARD = 18
    const val TOTAL_WINDOW_HOURS = WINDOW_HOURS_BACK + WINDOW_HOURS_FORWARD

    /**
     * Computes a clean 30-hour timeline window aligned to half-hour marks around `nowMs + shiftHours`.
     */
    fun computeWindowBounds(nowMs: Long, shiftHours: Int = 0): Pair<Long, Long> {
        val anchorMs = nowMs + shiftHours * 3600_000L
        val alignedAnchor = (anchorMs / SLOT_MS) * SLOT_MS
        val startMs = alignedAnchor - WINDOW_HOURS_BACK * 3600_000L
        val endMs = alignedAnchor + WINDOW_HOURS_FORWARD * 3600_000L
        return startMs to endMs
    }

    /**
     * Clips and orders [programs] cleanly into non-overlapping segments covering `[windowStartMs, windowEndMs]`,
     * inserting explicit gap segments where EPG entries are missing.
     */
    fun buildTimelineSegments(
        programs: List<EpgProgramEntity>,
        windowStartMs: Long,
        windowEndMs: Long
    ): List<EpgTimelineSegment> {
        if (windowEndMs <= windowStartMs) return emptyList()
        val sorted = programs
            .filter { it.endTimeMs > windowStartMs && it.startTimeMs < windowEndMs }
            .sortedBy { it.startTimeMs }

        if (sorted.isEmpty()) {
            return listOf(EpgTimelineSegment(windowStartMs, windowEndMs, null))
        }

        val segments = ArrayList<EpgTimelineSegment>(sorted.size * 2)
        var cursor = windowStartMs

        for (prog in sorted) {
            val clippedStart = prog.startTimeMs.coerceAtLeast(windowStartMs)
            val clippedEnd = prog.endTimeMs.coerceAtMost(windowEndMs)
            if (clippedEnd <= cursor) continue

            if (clippedStart > cursor) {
                segments.add(EpgTimelineSegment(cursor, clippedStart, null))
            }
            val actualStart = clippedStart.coerceAtLeast(cursor)
            if (clippedEnd > actualStart) {
                segments.add(EpgTimelineSegment(actualStart, clippedEnd, prog))
                cursor = clippedEnd
            }
        }

        if (cursor < windowEndMs) {
            segments.add(EpgTimelineSegment(cursor, windowEndMs, null))
        }
        return segments
    }

    /**
     * Computes horizontal start padding (in dp) so ongoing programs whose left edge has scrolled
     * past the visible timeline edge keep their title nicely aligned inside the visible cell area.
     */
    fun computeStickyTitleStartPaddingDp(
        segStartDp: Float,
        segWidthDp: Float,
        scrollOffsetDp: Float,
        minVisibleContentDp: Float = 88f
    ): Float {
        if (scrollOffsetDp <= segStartDp || segWidthDp <= 0f) return 0f
        val maxShift = (segWidthDp - minVisibleContentDp).coerceAtLeast(0f)
        return (scrollOffsetDp - segStartDp).coerceIn(0f, maxShift)
    }
}

private val CHANNEL_COL_WIDTH: Dp = 122.dp
private val ROW_HEIGHT_TV: Dp = 50.dp
private val ROW_HEIGHT_TOUCH: Dp = 56.dp
private val DP_PER_MINUTE: Dp = 3.2.dp

@Composable
fun LiveEpgGridView(
    channels: List<ChannelEntity>,
    totalCount: Int,
    epgProgramsByChannelId: Map<Long, List<EpgProgramEntity>>,
    windowStartMs: Long,
    windowEndMs: Long,
    shiftHours: Int,
    onShiftTimeline: (deltaHours: Int) -> Unit,
    onJumpToNow: () -> Unit,
    onLoadMore: () -> Unit,
    onWatchLive: (ChannelEntity) -> Unit,
    onWatchLiveFullscreen: ((ChannelEntity) -> Unit)? = null,
    onPlayCatchupProgram: (ChannelEntity, CatchupProgram) -> Unit,
    onOpenCatchup: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onChannelLongClick: ((ChannelEntity) -> Unit)? = null,
    onHideCategory: ((String) -> Unit)? = null,
    onLeftEdgePressed: (() -> Unit)? = null,
    isTv: Boolean = false,
    showChannelNumbers: Boolean = true,
    supportsLivePreview: Boolean = false,
    activePreviewChannelId: Long? = null,
    modifier: Modifier = Modifier
) {
    val nowMs = System.currentTimeMillis()
    val horizontalScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val totalMinutes = ((windowEndMs - windowStartMs) / 60_000L).coerceAtLeast(60L)
    val totalTimelineWidth = DP_PER_MINUTE * totalMinutes.toFloat()
    val slotCount = ((windowEndMs - windowStartMs) / EpgGridTimelineHelper.SLOT_MS).toInt().coerceAtLeast(1)

    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val dayFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.US) }

    var selectedEntry by remember { mutableStateOf<Pair<ChannelEntity, EpgProgramEntity>?>(null) }
    var longPressedProgram by remember { mutableStateOf<Pair<ChannelEntity, EpgProgramEntity>?>(null) }

    // Scroll timeline to "Now" (with 30 minutes of past context visible) whenever we snap to shiftHours == 0
    LaunchedEffect(windowStartMs, shiftHours) {
        val targetMs = if (nowMs in windowStartMs..windowEndMs) {
            (nowMs - 30L * 60_000L).coerceAtLeast(windowStartMs)
        } else {
            windowStartMs + (windowEndMs - windowStartMs) / 3L
        }
        val offsetMinutes = ((targetMs - windowStartMs) / 60_000f).coerceAtLeast(0f)
        val targetPx = with(density) { (DP_PER_MINUTE * offsetMinutes).toPx().toInt() }
        horizontalScrollState.scrollTo(targetPx)
    }

    val rangeLabel = remember(windowStartMs, windowEndMs, shiftHours) {
        if (shiftHours == 0) {
            "Past 12h ↔ Next 18h"
        } else {
            "${dayFmt.format(Date(windowStartMs))} – ${dayFmt.format(Date(windowEndMs))}"
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (isTv) {
            // On TV, keep the guide free of an extra row of timeline focus stops unless shifted away from Now.
            if (shiftHours != 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PeachyColors.PeachPrimary.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, PeachyColors.PeachPrimary),
                        modifier = Modifier
                            .tvFocusHighlight(RoundedCornerShape(10.dp))
                            .peachyClickable(
                                onClick = {
                                    onJumpToNow()
                                    if (nowMs in windowStartMs..windowEndMs) {
                                        val offsetMin = ((nowMs - 30L * 60_000L - windowStartMs) / 60_000f).coerceAtLeast(0f)
                                        val px = with(density) { (DP_PER_MINUTE * offsetMin).toPx().toInt() }
                                        scope.launch { horizontalScrollState.animateScrollTo(px) }
                                    }
                                }
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = "Back to Now",
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Back to Now",
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.PeachPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = rangeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
        // Timeline navigation strip: scroll back/forward by 12h or snap right back to Now
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PeachyColors.SurfaceDark,
                    border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
                    modifier = Modifier
                        .tvFocusHighlight(RoundedCornerShape(10.dp))
                        .clickable { onShiftTimeline(-12) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Earlier",
                            tint = PeachyColors.PeachPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Earlier",
                            style = MaterialTheme.typography.labelMedium,
                            color = PeachyColors.TextPrimary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (shiftHours == 0) PeachyColors.PeachPrimary.copy(alpha = 0.22f) else PeachyColors.SurfaceDark,
                    border = BorderStroke(
                        1.dp,
                        if (shiftHours == 0) PeachyColors.PeachPrimary else PeachyColors.BorderSubtle
                    ),
                    modifier = Modifier
                        .tvFocusHighlight(RoundedCornerShape(10.dp))
                        .clickable {
                            onJumpToNow()
                            if (nowMs in windowStartMs..windowEndMs) {
                                val offsetMin = ((nowMs - 30L * 60_000L - windowStartMs) / 60_000f).coerceAtLeast(0f)
                                val px = with(density) { (DP_PER_MINUTE * offsetMin).toPx().toInt() }
                                scope.launch { horizontalScrollState.animateScrollTo(px) }
                            }
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = "Jump to Now",
                            tint = PeachyColors.PeachPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Now",
                            style = MaterialTheme.typography.labelMedium,
                            color = PeachyColors.PeachPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PeachyColors.SurfaceDark,
                    border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
                    modifier = Modifier
                        .tvFocusHighlight(RoundedCornerShape(10.dp))
                        .clickable { onShiftTimeline(+12) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Later",
                            style = MaterialTheme.typography.labelMedium,
                            color = PeachyColors.TextPrimary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Later",
                            tint = PeachyColors.PeachPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = rangeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = PeachyColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        }

        // Sticky Top Time Ruler
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTv) 28.dp else 32.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(PeachyColors.SurfaceElevated),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(CHANNEL_COL_WIDTH)
                    .fillMaxHeight()
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "CHANNELS",
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.PeachSoft,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(horizontalScrollState)
            ) {
                Row(modifier = Modifier.width(totalTimelineWidth).fillMaxHeight()) {
                    for (slotIdx in 0 until slotCount) {
                        val slotTimeMs = windowStartMs + slotIdx * EpgGridTimelineHelper.SLOT_MS
                        val slotWidth = DP_PER_MINUTE * 30f
                        val isPastSlot = slotTimeMs + EpgGridTimelineHelper.SLOT_MS <= nowMs
                        val isMidnight = (slotTimeMs % (24L * 3600_000L)) < EpgGridTimelineHelper.SLOT_MS
                        Box(
                            modifier = Modifier
                                .width(slotWidth)
                                .fillMaxHeight()
                                .padding(start = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = if (slotIdx == 0 || isMidnight) {
                                    "${dayFmt.format(Date(slotTimeMs))} ${timeFmt.format(Date(slotTimeMs))}"
                                } else {
                                    timeFmt.format(Date(slotTimeMs))
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPastSlot) PeachyColors.TextSecondary.copy(alpha = 0.7f) else PeachyColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }

                // Vertical "NOW" marker on the time ruler
                if (nowMs in windowStartMs..windowEndMs) {
                    val nowOffsetDp = DP_PER_MINUTE * ((nowMs - windowStartMs) / 60_000f)
                    Box(
                        modifier = Modifier
                            .offset(x = nowOffsetDp)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(PeachyColors.PeachPrimary)
                    )
                }
            }
        }

        HorizontalDivider(color = PeachyColors.BorderSubtle)

        // Scrollable Channel Rows
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (isTv) 1.5.dp else 2.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            items(channels, key = { it.id }) { channel ->
                val rawProgs = epgProgramsByChannelId[channel.id].orEmpty()
                val segments = remember(rawProgs, windowStartMs, windowEndMs) {
                    EpgGridTimelineHelper.buildTimelineSegments(rawProgs, windowStartMs, windowEndMs)
                }
                EpgChannelTimelineRow(
                    channel = channel,
                    segments = segments,
                    nowMs = nowMs,
                    windowStartMs = windowStartMs,
                    windowEndMs = windowEndMs,
                    totalTimelineWidth = totalTimelineWidth,
                    horizontalScrollState = horizontalScrollState,
                    timeFmt = timeFmt,
                    isTv = isTv,
                    showChannelNumbers = showChannelNumbers,
                    isPreviewing = supportsLivePreview && channel.id == activePreviewChannelId,
                    onLeftEdgePressed = onLeftEdgePressed,
                    onWatchLive = { onWatchLive(channel) },
                    onOpenCatchup = { onOpenCatchup(channel) },
                    onToggleFavorite = { onToggleFavorite(channel) },
                    onChannelLongClick = onChannelLongClick?.let { handler -> { handler(channel) } },
                    onProgramClick = { prog ->
                        val isLiveNow = nowMs in prog.startTimeMs..prog.endTimeMs
                        if (supportsLivePreview && isLiveNow) {
                            onWatchLive(channel)
                        } else {
                            selectedEntry = channel to prog
                        }
                    },
                    onProgramLongClick = { prog ->
                        longPressedProgram = channel to prog
                    }
                )
            }

            if (channels.size < totalCount) {
                item(key = "epg_grid_load_more") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        OutlinedButton(
                            onClick = onLoadMore,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                        ) {
                            Text("Load More (${channels.size} of $totalCount)")
                        }
                    }
                }
            }
        }
    }

    longPressedProgram?.let { (channel, program) ->
        val catchupCutoffMs = if (channel.catchupDays > 0) {
            nowMs - channel.catchupDays.coerceIn(1, 14) * 24L * 3600_000L
        } else {
            Long.MAX_VALUE
        }
        val canCatchup = channel.catchupDays > 0 && program.startTimeMs <= nowMs && program.endTimeMs >= catchupCutoffMs
        EpgProgramQuickActionsDialog(
            channel = channel,
            program = program,
            canCatchup = canCatchup,
            showJumpToNow = shiftHours != 0,
            onToggleFavorite = { onToggleFavorite(channel) },
            onWatchLiveFullscreen = { (onWatchLiveFullscreen ?: onWatchLive)(channel) },
            onPlayCatchup = if (canCatchup) {
                {
                    onPlayCatchupProgram(
                        channel,
                        CatchupProgram(
                            id = "epg_${program.id}",
                            title = program.title,
                            description = program.description,
                            startTimeMs = program.startTimeMs,
                            endTimeMs = program.endTimeMs,
                            hasArchive = true,
                            isNowPlaying = nowMs in program.startTimeMs..program.endTimeMs
                        )
                    )
                }
            } else null,
            onShowDetails = { selectedEntry = channel to program },
            onOpenCatchupArchive = if (channel.catchupDays > 0) ({ onOpenCatchup(channel) }) else null,
            onHideCategory = onHideCategory,
            onJumpToNow = {
                onJumpToNow()
                if (nowMs in windowStartMs..windowEndMs) {
                    val offsetMin = ((nowMs - 30L * 60_000L - windowStartMs) / 60_000f).coerceAtLeast(0f)
                    val px = with(density) { (DP_PER_MINUTE * offsetMin).toPx().toInt() }
                    scope.launch { horizontalScrollState.animateScrollTo(px) }
                }
            },
            onDismiss = { longPressedProgram = null }
        )
    }

    selectedEntry?.let { (channel, program) ->
        EpgGridProgramDialog(
            channel = channel,
            program = program,
            nowMs = nowMs,
            onWatchLive = {
                selectedEntry = null
                (onWatchLiveFullscreen ?: onWatchLive)(channel)
            },
            onToggleFavorite = { onToggleFavorite(channel) },
            onPlayCatchup = {
                selectedEntry = null
                onPlayCatchupProgram(
                    channel,
                    CatchupProgram(
                        id = "epg_${program.id}",
                        title = program.title,
                        description = program.description,
                        startTimeMs = program.startTimeMs,
                        endTimeMs = program.endTimeMs,
                        hasArchive = true,
                        isNowPlaying = nowMs in program.startTimeMs..program.endTimeMs
                    )
                )
            },
            onDismiss = { selectedEntry = null }
        )
    }
}

@Composable
private fun EpgChannelTimelineRow(
    channel: ChannelEntity,
    segments: List<EpgTimelineSegment>,
    nowMs: Long,
    windowStartMs: Long,
    windowEndMs: Long,
    totalTimelineWidth: Dp,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    timeFmt: SimpleDateFormat,
    isTv: Boolean = false,
    showChannelNumbers: Boolean = true,
    isPreviewing: Boolean = false,
    onLeftEdgePressed: (() -> Unit)? = null,
    onWatchLive: () -> Unit,
    onOpenCatchup: () -> Unit,
    onToggleFavorite: () -> Unit,
    onChannelLongClick: (() -> Unit)? = null,
    onProgramClick: (EpgProgramEntity) -> Unit,
    onProgramLongClick: (EpgProgramEntity) -> Unit
) {
    val density = LocalDensity.current
    val scrollOffsetDp = with(density) { horizontalScrollState.value.toDp().value }
    val rowHeight = if (isTv) ROW_HEIGHT_TV else ROW_HEIGHT_TOUCH
    val catchupCutoffMs = if (channel.catchupDays > 0) {
        nowMs - channel.catchupDays.coerceIn(1, 14) * 24L * 3600_000L
    } else {
        Long.MAX_VALUE
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .background(PeachyColors.ObsidianBg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Sticky Left Channel Cell (Left D-pad here reveals auto-hiding Categories panel on TV)
        Surface(
            color = if (isPreviewing) PeachyColors.PeachPrimary.copy(alpha = 0.16f) else PeachyColors.SurfaceDark,
            border = if (isPreviewing) BorderStroke(1.5.dp, PeachyColors.PeachPrimary) else null,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .width(CHANNEL_COL_WIDTH)
                .fillMaxHeight()
                .padding(end = 3.dp)
                .then(
                    if (isTv && onLeftEdgePressed != null) {
                        Modifier.onPreviewKeyEvent { keyEvent ->
                            val native = keyEvent.nativeKeyEvent
                            if (keyEvent.type == KeyEventType.KeyDown &&
                                native.keyCode == TvRemoteKeyPolicy.KEYCODE_DPAD_LEFT &&
                                native.repeatCount == 0
                            ) {
                                onLeftEdgePressed()
                                true
                            } else {
                                false
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .tvFocusHighlight(RoundedCornerShape(8.dp))
                .peachyClickable(
                    onClick = onWatchLive,
                    onLongClick = onChannelLongClick
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isTv) 24.dp else 26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(PeachyColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (!channel.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = channel.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(2.dp)
                        )
                    } else {
                        Text(
                            text = channel.name.take(2).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = PeachyColors.PeachPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(5.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = PeachyColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Visual indicators only (no tiny nested focus traps — hold OK for Favorites & Catch-Up)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showChannelNumbers && channel.channelNumber > 0) {
                            Text(
                                text = "#${channel.channelNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.PeachSoft,
                                maxLines = 1
                            )
                        }
                        if (channel.isFavorite) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Favorite",
                                tint = PeachyColors.AmberStar,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                        if (channel.catchupDays > 0) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = "Catch-Up",
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }
        }

        // Horizontally Scrollable Program Strip (synced with ruler & all rows)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(horizontalScrollState)
        ) {
            Row(
                modifier = Modifier
                    .width(totalTimelineWidth)
                    .fillMaxHeight()
            ) {
                var runningStartDp = 0f
                for (seg in segments) {
                    val segWidthDp = (DP_PER_MINUTE.value * seg.durationMinutes).coerceAtLeast(18f)
                    val segWidth = segWidthDp.dp
                    val stickyPadDp = EpgGridTimelineHelper.computeStickyTitleStartPaddingDp(
                        segStartDp = runningStartDp,
                        segWidthDp = segWidthDp,
                        scrollOffsetDp = scrollOffsetDp
                    )
                    runningStartDp += segWidthDp

                    val prog = seg.program
                    if (prog == null) {
                        Box(
                            modifier = Modifier
                                .width(segWidth)
                                .fillMaxHeight()
                                .padding(horizontal = 1.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(PeachyColors.SurfaceDark.copy(alpha = 0.55f))
                                .tvFocusHighlight(RoundedCornerShape(7.dp))
                                .peachyClickable(
                                    onClick = onWatchLive,
                                    onLongClick = onChannelLongClick
                                )
                                .padding(start = (8f + stickyPadDp).dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (segWidth >= 80.dp) {
                                Text(
                                    text = if (isTv) {
                                        "No guide data • OK to watch"
                                    } else {
                                        "No guide data • Tap to watch live"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PeachyColors.TextSecondary.copy(alpha = 0.55f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        val isLiveNow = nowMs in prog.startTimeMs..prog.endTimeMs
                        val isPast = prog.endTimeMs <= nowMs
                        val canCatchup = channel.catchupDays > 0 && prog.startTimeMs <= nowMs && prog.endTimeMs >= catchupCutoffMs

                        val bgColor = when {
                            isLiveNow -> PeachyColors.PeachPrimary.copy(alpha = 0.22f)
                            isPast -> PeachyColors.SurfaceDark.copy(alpha = 0.72f)
                            else -> PeachyColors.SurfaceElevated
                        }
                        val borderColor = when {
                            isLiveNow -> PeachyColors.PeachPrimary
                            else -> PeachyColors.BorderSubtle
                        }

                        Box(
                            modifier = Modifier
                                .width(segWidth)
                                .fillMaxHeight()
                                .padding(horizontal = 1.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(bgColor)
                                .border(
                                    width = if (isLiveNow) 1.2.dp else 0.7.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .tvFocusHighlight(RoundedCornerShape(7.dp))
                                .peachyClickable(
                                    onClick = { onProgramClick(prog) },
                                    onLongClick = { onProgramLongClick(prog) }
                                )
                                .padding(start = (8f + stickyPadDp).dp, end = 8.dp, top = 3.dp, bottom = 3.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (isLiveNow) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(PeachyColors.LiveEmerald)
                                        )
                                    } else if (isPast && canCatchup) {
                                        Icon(
                                            imageVector = Icons.Filled.Replay,
                                            contentDescription = "Catch-Up available",
                                            tint = PeachyColors.PeachPrimary,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                    Text(
                                        text = prog.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isPast && !canCatchup) PeachyColors.TextSecondary else PeachyColors.TextPrimary,
                                        fontWeight = if (isLiveNow) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (segWidth >= 68.dp) {
                                    Text(
                                        text = "${timeFmt.format(Date(prog.startTimeMs))} – ${timeFmt.format(Date(prog.endTimeMs))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLiveNow) PeachyColors.PeachSoft else PeachyColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Subtle vertical NOW line through each channel row
            if (nowMs in windowStartMs..windowEndMs) {
                val nowOffsetDp = DP_PER_MINUTE * ((nowMs - windowStartMs) / 60_000f)
                Box(
                    modifier = Modifier
                        .offset(x = nowOffsetDp)
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(PeachyColors.PeachPrimary.copy(alpha = 0.75f))
                )
            }
        }
    }
}

@Composable
private fun EpgGridProgramDialog(
    channel: ChannelEntity,
    program: EpgProgramEntity,
    nowMs: Long,
    onWatchLive: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayCatchup: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateTimeFmt = remember { SimpleDateFormat("EEE, MMM d • h:mm a", Locale.US) }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }

    val isLiveNow = nowMs in program.startTimeMs..program.endTimeMs
    val isPast = program.endTimeMs <= nowMs
    val catchupCutoffMs = if (channel.catchupDays > 0) {
        nowMs - channel.catchupDays.coerceIn(1, 14) * 24L * 3600_000L
    } else {
        Long.MAX_VALUE
    }
    val canCatchup = channel.catchupDays > 0 && program.startTimeMs <= nowMs && program.endTimeMs >= catchupCutoffMs
    val durationMin = ((program.endTimeMs - program.startTimeMs) / 60_000L).coerceAtLeast(1L)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PeachyColors.SurfaceDark,
            border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = PeachyColors.PeachPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = program.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = PeachyColors.TextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.tvFocusHighlight(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = PeachyColors.TextSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusLabel = when {
                        isLiveNow -> "LIVE NOW"
                        isPast && canCatchup -> "CATCH-UP AVAILABLE"
                        isPast -> "AIRED"
                        else -> "UPCOMING"
                    }
                    val statusColor = when {
                        isLiveNow -> PeachyColors.LiveEmerald
                        canCatchup -> PeachyColors.PeachPrimary
                        else -> PeachyColors.TextSecondary
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "${dateTimeFmt.format(Date(program.startTimeMs))} – ${timeFmt.format(Date(program.endTimeMs))} (${durationMin}m)",
                        style = MaterialTheme.typography.labelMedium,
                        color = PeachyColors.TextSecondary
                    )
                }

                if (program.description.isNotBlank()) {
                    Text(
                        text = program.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isPast && canCatchup) {
                        Button(
                            onClick = onPlayCatchup,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PeachyColors.PeachPrimary,
                                contentColor = PeachyColors.OnPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).tvFocusHighlight(RoundedCornerShape(12.dp))
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Watch Catch-Up", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onWatchLive,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                        ) {
                            Text("Live")
                        }
                    } else {
                        Button(
                            onClick = onWatchLive,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PeachyColors.PeachPrimary,
                                contentColor = PeachyColors.OnPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).tvFocusHighlight(RoundedCornerShape(12.dp))
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Watch Live", fontWeight = FontWeight.Bold)
                        }
                        if (isLiveNow && canCatchup) {
                            OutlinedButton(
                                onClick = onPlayCatchup,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("From Start")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onToggleFavorite,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (channel.isFavorite) "Remove favorite" else "Favorite",
                            tint = if (channel.isFavorite) PeachyColors.AmberStar else PeachyColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
