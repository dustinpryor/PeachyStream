package com.peachystream.iptv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.peachystream.iptv.data.catchup.CatchupProgram
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.data.local.LiveSortOrder
import com.peachystream.iptv.player.LiveChannelTapAction
import com.peachystream.iptv.player.LivePreviewPolicy
import com.peachystream.iptv.ui.ChannelNowNext
import com.peachystream.iptv.ui.ListFilterState
import com.peachystream.iptv.ui.components.ChannelQuickActionsDialog
import com.peachystream.iptv.ui.components.LiveCategoryQuickActionsDialog
import com.peachystream.iptv.ui.components.LiveChannelPreviewPanel
import com.peachystream.iptv.ui.components.LiveEpgGridView
import com.peachystream.iptv.ui.components.LiveTvBackAction
import com.peachystream.iptv.ui.components.ReorderFavoritesDialog
import com.peachystream.iptv.ui.components.SortOrderDialog
import com.peachystream.iptv.ui.components.TvRemoteKeyPolicy
import com.peachystream.iptv.ui.components.onTvBackPressHandler
import com.peachystream.iptv.ui.components.peachyClickable
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val SMART_LIVE_CATEGORIES = setOf("Favorites", "Recently Watched", "Catch-Up", "All")

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun LiveTvScreen(
    channels: List<ChannelEntity>,
    totalCount: Int,
    categories: List<String>,
    hiddenCategoryCount: Int,
    filterState: ListFilterState,
    nowNextMap: Map<Long, ChannelNowNext>,
    liveViewMode: String = "CARDS",
    sortOrder: LiveSortOrder = LiveSortOrder.CHANNEL_NUMBER,
    showChannelNumbers: Boolean = true,
    favoriteChannels: List<ChannelEntity> = emptyList(),
    epgGridProgramsByChannelId: Map<Long, List<EpgProgramEntity>> = emptyMap(),
    epgGridWindowStartMs: Long = 0L,
    epgGridWindowEndMs: Long = 0L,
    epgGridShiftHours: Int = 0,
    catchupChannel: ChannelEntity? = null,
    catchupPrograms: List<CatchupProgram> = emptyList(),
    isLoadingCatchup: Boolean = false,
    isTv: Boolean = false,
    supportsLivePreview: Boolean = false,
    previewChannel: ChannelEntity? = null,
    previewNowNext: ChannelNowNext? = null,
    previewIsBuffering: Boolean = false,
    previewIsMuted: Boolean = false,
    previewErrorText: String? = null,
    onAttachPreviewView: (PlayerView) -> Unit = {},
    onDetachPreviewView: (PlayerView?) -> Unit = {},
    onTogglePreviewMute: () -> Unit = {},
    onRetryPreview: () -> Unit = {},
    onClosePreview: () -> Unit = {},
    onStartPreview: (ChannelEntity) -> Unit = {},
    onOpenFullscreenFromPreview: (ChannelEntity) -> Unit = {},
    onSelectSortOrder: (LiveSortOrder) -> Unit = {},
    onSaveFavoriteOrder: (List<Long>) -> Unit = {},
    onMoveFavoriteChannel: (Long, Int) -> Unit = { _, _ -> },
    onShiftEpgGridTimeline: (Int) -> Unit = {},
    onJumpEpgGridToNow: () -> Unit = {},
    onCategorySelect: (String) -> Unit,
    onToggleFavoritesOnly: (Boolean) -> Unit,
    onManageCategories: () -> Unit,
    onHideCategory: ((String) -> Unit)? = null,
    onFocusMainMenu: (() -> Unit)? = null,
    onLoadMore: () -> Unit,
    onChannelClick: (ChannelEntity) -> Unit,
    onOpenCatchup: (ChannelEntity) -> Unit = {},
    onDismissCatchup: () -> Unit = {},
    onPlayCatchupProgram: (ChannelEntity, CatchupProgram) -> Unit = { _, _ -> },
    onToggleFavorite: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedCategory = filterState.category
    val isGridMode = liveViewMode.equals("GRID", ignoreCase = true)
    var longPressedChannel by remember { mutableStateOf<ChannelEntity?>(null) }
    var longPressedCategory by remember { mutableStateOf<String?>(null) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showReorderFavoritesDialog by remember { mutableStateOf(false) }

    // On Android TV, hide the Categories sidebar by default to maximize EPG width.
    // Reveal it on Back or Left-edge press, and collapse automatically when returning to the guide.
    var showTvCategories by remember { mutableStateOf(false) }
    var isCategoriesFocused by remember { mutableStateOf(false) }
    var isGuideFocused by remember { mutableStateOf(false) }
    val categoriesListState = rememberLazyListState()
    val selectedCategoryFocusRequester = remember { FocusRequester() }
    val categoriesFallbackFocusRequester = remember { FocusRequester() }
    val guideFocusRequester = remember { FocusRequester() }
    val tvFocusScope = rememberCoroutineScope()

    val openTvCategoriesDrawer: () -> Unit = {
        showTvCategories = true
        tvFocusScope.launch {
            withFrameNanos { }
            val targetIndex = categories.indexOf(selectedCategory).takeIf { it >= 0 } ?: 0
            if (categories.isNotEmpty()) {
                categoriesListState.scrollToItem(targetIndex)
                withFrameNanos { }
            }
            val focused = runCatching { selectedCategoryFocusRequester.requestFocus() }.isSuccess
            if (!focused) {
                runCatching { categoriesFallbackFocusRequester.requestFocus() }
            }
        }
    }

    val closeTvCategoriesDrawer: () -> Unit = {
        showTvCategories = false
        tvFocusScope.launch {
            withFrameNanos { }
            runCatching { guideFocusRequester.requestFocus() }
        }
    }

    val previewActive = supportsLivePreview && previewChannel != null
    val previewHeight = LivePreviewPolicy.computePreviewHeightDp(
        LocalConfiguration.current.screenHeightDp
    ).dp

    val tvBackAction = TvRemoteKeyPolicy.resolveLiveTvBackActionWithDrawer(
        isTv = isTv,
        categoriesVisible = showTvCategories,
        isGuideFocused = isGuideFocused,
        isCategoriesFocused = isCategoriesFocused,
        hasMainMenuRail = onFocusMainMenu != null
    )

    val handleShortTvBack: () -> Unit = {
        when (tvBackAction) {
            LiveTvBackAction.FOCUS_CATEGORIES -> openTvCategoriesDrawer()
            LiveTvBackAction.FOCUS_MAIN_MENU -> {
                showTvCategories = false
                onFocusMainMenu?.invoke()
            }
            LiveTvBackAction.PASS_THROUGH -> Unit
        }
    }

    // Fallback BackHandler for non-key back events (e.g. gesture/system back)
    BackHandler(enabled = tvBackAction != LiveTvBackAction.PASS_THROUGH) {
        handleShortTvBack()
    }

    val handleChannelTap: (ChannelEntity) -> Unit = { channel ->
        when (LivePreviewPolicy.resolveChannelTap(supportsLivePreview, previewChannel?.id, channel.id)) {
            LiveChannelTapAction.OPEN_FULLSCREEN_DIRECT -> onChannelClick(channel)
            LiveChannelTapAction.START_OR_SWITCH_PREVIEW -> onStartPreview(channel)
            LiveChannelTapAction.EXPAND_PREVIEW_TO_FULLSCREEN -> onOpenFullscreenFromPreview(channel)
        }
    }
    val openFullscreenDirect: (ChannelEntity) -> Unit = { ch ->
        if (previewChannel?.id == ch.id) {
            onOpenFullscreenFromPreview(ch)
        } else {
            onChannelClick(ch)
        }
    }

    val guideContent: @Composable () -> Unit = {
        if (channels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = when (selectedCategory) {
                            "Favorites" -> Icons.Outlined.StarBorder
                            "Recently Watched" -> Icons.Filled.History
                            "Catch-Up" -> Icons.Filled.Replay
                            else -> Icons.Filled.LiveTv
                        },
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.5f),
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when (selectedCategory) {
                            "Favorites" -> "No favorite channels yet"
                            "Recently Watched" -> "No recently watched channels"
                            "Catch-Up" -> "No catch-up channels found"
                            else -> "No matching channels"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = PeachyColors.TextPrimary
                    )
                    Text(
                        text = when (selectedCategory) {
                            "Favorites" -> if (isTv) {
                                "Hold OK on any channel or program to add it to Favorites."
                            } else {
                                "Tap the star or press and hold a channel to pin it here."
                            }
                            "Recently Watched" -> "Channels you watch in Live TV or Sports will appear here."
                            "Catch-Up" -> "Try switching to All channels or another category."
                            else -> "Try selecting another category."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary
                    )
                    if (selectedCategory == "Favorites" || selectedCategory == "Recently Watched" || selectedCategory == "Catch-Up") {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { onCategorySelect("All") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                        ) {
                            Text("Browse All Channels")
                        }
                    }
                }
            }
        } else if (isGridMode) {
            LiveEpgGridView(
                channels = channels,
                totalCount = totalCount,
                epgProgramsByChannelId = epgGridProgramsByChannelId,
                windowStartMs = epgGridWindowStartMs,
                windowEndMs = epgGridWindowEndMs,
                shiftHours = epgGridShiftHours,
                onShiftTimeline = onShiftEpgGridTimeline,
                onJumpToNow = onJumpEpgGridToNow,
                onLoadMore = onLoadMore,
                onWatchLive = handleChannelTap,
                onWatchLiveFullscreen = openFullscreenDirect,
                onPlayCatchupProgram = onPlayCatchupProgram,
                onOpenCatchup = onOpenCatchup,
                onToggleFavorite = onToggleFavorite,
                onChannelLongClick = { ch -> longPressedChannel = ch },
                onHideCategory = onHideCategory,
                onLeftEdgePressed = if (isTv && !showTvCategories) openTvCategoriesDrawer else null,
                isTv = isTv,
                showChannelNumbers = showChannelNumbers,
                supportsLivePreview = supportsLivePreview,
                activePreviewChannelId = if (previewActive) previewChannel?.id else null,
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(guideFocusRequester)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 290.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(guideFocusRequester)
            ) {
                items(channels, key = { it.id }) { channel ->
                    ChannelCard(
                        channel = channel,
                        nowNext = nowNextMap[channel.id],
                        isTv = isTv,
                        showChannelNumbers = showChannelNumbers,
                        isPreviewing = previewActive && previewChannel?.id == channel.id,
                        onClick = { handleChannelTap(channel) },
                        onLongClick = { longPressedChannel = channel },
                        onOpenCatchup = { onOpenCatchup(channel) },
                        onToggleFavorite = { onToggleFavorite(channel) }
                    )
                }
                if (channels.size < totalCount) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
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
    }

    if (isTv) {
        // Android TV Layout: Categories sidebar stays hidden by default so EPG Grid gets full width.
        // Revealed on Back or Left from the left edge; collapses automatically when picking a category or pressing Right.
        Row(
            modifier = modifier
                .fillMaxSize()
                .background(PeachyColors.ObsidianBg)
                .onTvBackPressHandler(
                    enabled = isTv && (tvBackAction != LiveTvBackAction.PASS_THROUGH || previewActive),
                    canLongPress = previewActive && previewChannel != null,
                    onShortBack = handleShortTvBack,
                    onLongBack = {
                        previewChannel?.let { ch ->
                            showTvCategories = false
                            onOpenFullscreenFromPreview(ch)
                        }
                    }
                )
        ) {
            AnimatedVisibility(
                visible = showTvCategories,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut()
            ) {
                Row(modifier = Modifier.fillMaxHeight()) {
                    Surface(
                        color = PeachyColors.SurfaceDark,
                        modifier = Modifier
                            .width(196.dp)
                            .fillMaxHeight()
                            .onFocusChanged { isCategoriesFocused = it.hasFocus }
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    when (keyEvent.nativeKeyEvent.keyCode) {
                                        TvRemoteKeyPolicy.KEYCODE_DPAD_RIGHT -> {
                                            closeTvCategoriesDrawer()
                                            true
                                        }
                                        TvRemoteKeyPolicy.KEYCODE_DPAD_LEFT -> {
                                            if (onFocusMainMenu != null) {
                                                showTvCategories = false
                                                onFocusMainMenu.invoke()
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        else -> false
                                    }
                                } else {
                                    false
                                }
                            }
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            val hasSelectedInList = selectedCategory in categories
                            LazyColumn(
                                state = categoriesListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(categories, key = { _, cat -> cat }) { index, category ->
                                    val isSelected = selectedCategory == category
                                    val attachFocusTarget = isSelected || (!hasSelectedInList && index == 0)
                                    val isFavoritesCat = category == "Favorites"
                                    val isRecentCat = category == "Recently Watched"
                                    val isCatchupCat = category == "Catch-Up"
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) PeachyColors.PeachPrimary else PeachyColors.SurfaceElevated.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (attachFocusTarget) {
                                                    Modifier.focusRequester(selectedCategoryFocusRequester)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .tvFocusHighlight(RoundedCornerShape(10.dp))
                                            .peachyClickable(
                                                onClick = {
                                                    onCategorySelect(category)
                                                    closeTvCategoriesDrawer()
                                                },
                                                onLongClick = { longPressedCategory = category }
                                            )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                        ) {
                                            when {
                                                isFavoritesCat -> Icon(
                                                    imageVector = if (isSelected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                    contentDescription = null,
                                                    tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.AmberStar,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                isRecentCat -> Icon(
                                                    imageVector = Icons.Filled.History,
                                                    contentDescription = null,
                                                    tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.PeachPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                isCatchupCat -> Icon(
                                                    imageVector = Icons.Filled.Replay,
                                                    contentDescription = null,
                                                    tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.PeachPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = category,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) PeachyColors.OnPrimary else PeachyColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = PeachyColors.BorderSubtle)

                            if (selectedCategory == "Favorites" && (favoriteChannels.size > 1 || channels.size > 1)) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PeachyColors.PeachPrimary.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 8.dp, end = 8.dp, top = 8.dp)
                                        .tvFocusHighlight(RoundedCornerShape(10.dp))
                                        .peachyClickable(onClick = { showReorderFavoritesDialog = true })
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SwapVert,
                                            contentDescription = "Reorder Favorites",
                                            tint = PeachyColors.PeachPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Reorder Favorites",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = PeachyColors.PeachPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PeachyColors.SurfaceElevated,
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(categoriesFallbackFocusRequester)
                                        .tvFocusHighlight(RoundedCornerShape(10.dp))
                                        .peachyClickable(onClick = { showSortDialog = true })
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Sort,
                                            contentDescription = "Sort channels",
                                            tint = if (sortOrder != LiveSortOrder.CHANNEL_NUMBER) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Sort",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PeachyColors.TextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PeachyColors.SurfaceElevated,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusHighlight(RoundedCornerShape(10.dp))
                                        .peachyClickable(onClick = onManageCategories)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.VisibilityOff,
                                            contentDescription = "Hide categories",
                                            tint = if (hiddenCategoryCount > 0) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Hide",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (hiddenCategoryCount > 0) PeachyColors.PeachPrimary else PeachyColors.TextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    VerticalDivider(color = PeachyColors.BorderSubtle)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onFocusChanged { isGuideFocused = it.hasFocus }
                    .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)
            ) {
                AnimatedVisibility(
                    visible = previewActive,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    previewChannel?.let { previewCh ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LiveChannelPreviewPanel(
                                channel = previewCh,
                                nowNext = previewNowNext ?: nowNextMap[previewCh.id],
                                isBuffering = previewIsBuffering,
                                isMuted = previewIsMuted,
                                errorText = previewErrorText,
                                panelHeight = previewHeight,
                                isTv = true,
                                showChannelNumbers = showChannelNumbers,
                                onAttachPlayerView = onAttachPreviewView,
                                onDetachPlayerView = onDetachPreviewView,
                                onOpenFullscreen = { onOpenFullscreenFromPreview(previewCh) },
                                onToggleMute = onTogglePreviewMute,
                                onToggleFavorite = { onToggleFavorite(previewCh) },
                                onOpenCatchup = { onOpenCatchup(previewCh) },
                                onRetry = onRetryPreview,
                                onClose = onClosePreview
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                // Compact single-line status & remote hint bar (zero D-pad focus stops)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 5.dp, start = 2.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val subtitleParts = buildList {
                        add(selectedCategory)
                        add("$totalCount channels")
                        if (selectedCategory == "Favorites") add("Custom order")
                        else if (sortOrder != LiveSortOrder.CHANNEL_NUMBER) add("Sorted: ${sortOrder.shortLabel}")
                        if (hiddenCategoryCount > 0) add("$hiddenCategoryCount hidden")
                    }.joinToString(" • ")
                    Text(
                        text = subtitleParts,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PeachyColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (previewActive) {
                            "◀/Back: Categories • Hold Back: Fullscreen • Hold OK: Options"
                        } else {
                            "◀/Back: Categories • Hold OK: Options"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1
                    )
                }

                guideContent()
            }
        }
    } else {
        // Phone & Tablet Layout: top horizontal category chips (simplified — no search bar or grid toggle chip).
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(PeachyColors.ObsidianBg)
                .padding(horizontal = 16.dp, vertical = if (previewActive) 8.dp else 12.dp)
        ) {
            AnimatedVisibility(
                visible = previewActive,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                previewChannel?.let { previewCh ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LiveChannelPreviewPanel(
                            channel = previewCh,
                            nowNext = previewNowNext ?: nowNextMap[previewCh.id],
                            isBuffering = previewIsBuffering,
                            isMuted = previewIsMuted,
                            errorText = previewErrorText,
                            panelHeight = previewHeight,
                            isTv = false,
                            showChannelNumbers = showChannelNumbers,
                            onAttachPlayerView = onAttachPreviewView,
                            onDetachPlayerView = onDetachPreviewView,
                            onOpenFullscreen = { onOpenFullscreenFromPreview(previewCh) },
                            onToggleMute = onTogglePreviewMute,
                            onToggleFavorite = { onToggleFavorite(previewCh) },
                            onOpenCatchup = { onOpenCatchup(previewCh) },
                            onRetry = onRetryPreview,
                            onClose = onClosePreview
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            if (previewActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(categories) { category ->
                            val isSelected = selectedCategory == category
                            val isFavoritesCat = category == "Favorites"
                            val isRecentCat = category == "Recently Watched"
                            val isCatchupCat = category == "Catch-Up"
                            FilterChip(
                                selected = isSelected,
                                onClick = { onCategorySelect(category) },
                                label = { Text(category) },
                                leadingIcon = when {
                                    isFavoritesCat -> {
                                        {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = null,
                                                tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.AmberStar,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    isRecentCat -> {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.History,
                                                contentDescription = null,
                                                tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.PeachPrimary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    isCatchupCat -> {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Replay,
                                                contentDescription = null,
                                                tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.PeachPrimary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    else -> null
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = PeachyColors.SurfaceDark,
                                    labelColor = PeachyColors.TextSecondary,
                                    selectedContainerColor = PeachyColors.PeachPrimary,
                                    selectedLabelColor = PeachyColors.OnPrimary
                                ),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                            )
                        }
                    }
                    if (selectedCategory == "Favorites" && (favoriteChannels.size > 1 || channels.size > 1)) {
                        IconButton(
                            onClick = { showReorderFavoritesDialog = true },
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapVert,
                                contentDescription = "Reorder Favorites",
                                tint = PeachyColors.PeachPrimary
                            )
                        }
                    }
                    IconButton(
                        onClick = { showSortDialog = true },
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort channels",
                            tint = if (sortOrder != LiveSortOrder.CHANNEL_NUMBER) PeachyColors.PeachPrimary else PeachyColors.TextSecondary
                        )
                    }
                    IconButton(
                        onClick = onManageCategories,
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VisibilityOff,
                            contentDescription = "Hide categories",
                            tint = if (hiddenCategoryCount > 0) PeachyColors.PeachPrimary else PeachyColors.TextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Live TV",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PeachyColors.TextPrimary
                        )
                        val subtitleParts = buildList {
                            add("$totalCount channels")
                            if (selectedCategory == "Favorites") add("Custom order")
                            else if (sortOrder != LiveSortOrder.CHANNEL_NUMBER) add("Sorted: ${sortOrder.shortLabel}")
                            if (hiddenCategoryCount > 0) add("$hiddenCategoryCount hidden")
                        }.joinToString(" • ")
                        Text(
                            text = subtitleParts,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (selectedCategory == "Favorites" && (favoriteChannels.size > 1 || channels.size > 1)) {
                            IconButton(
                                onClick = { showReorderFavoritesDialog = true },
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapVert,
                                    contentDescription = "Reorder Favorites",
                                    tint = PeachyColors.PeachPrimary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSortDialog = true },
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Sort channels",
                                tint = if (sortOrder != LiveSortOrder.CHANNEL_NUMBER) PeachyColors.PeachPrimary else PeachyColors.TextSecondary
                            )
                        }
                        IconButton(
                            onClick = onManageCategories,
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VisibilityOff,
                                contentDescription = "Hide categories",
                                tint = if (hiddenCategoryCount > 0) PeachyColors.PeachPrimary else PeachyColors.TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(categories) { category ->
                        val isSelected = selectedCategory == category
                        val isFavoritesCat = category == "Favorites"
                        val isRecentCat = category == "Recently Watched"
                        val isCatchupCat = category == "Catch-Up"
                        FilterChip(
                            selected = isSelected,
                            onClick = { onCategorySelect(category) },
                            label = { Text(category) },
                            leadingIcon = when {
                                isFavoritesCat -> {
                                    {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                            contentDescription = null,
                                            tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.AmberStar,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                isRecentCat -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.History,
                                            contentDescription = null,
                                            tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.PeachPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                isCatchupCat -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Replay,
                                            contentDescription = null,
                                            tint = if (isSelected) PeachyColors.OnPrimary else PeachyColors.PeachPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                else -> null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PeachyColors.SurfaceDark,
                                labelColor = PeachyColors.TextSecondary,
                                selectedContainerColor = PeachyColors.PeachPrimary,
                                selectedLabelColor = PeachyColors.OnPrimary
                            ),
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            guideContent()
        }
    }

    if (showSortDialog) {
        SortOrderDialog(
            title = "Sort Live Channels",
            options = LiveSortOrder.entries.map { it to it.label },
            selected = sortOrder,
            onSelect = onSelectSortOrder,
            onDismiss = { showSortDialog = false }
        )
    }

    if (showReorderFavoritesDialog) {
        val listToReorder = favoriteChannels.ifEmpty {
            channels.filter { it.isFavorite }
        }
        ReorderFavoritesDialog(
            favoriteChannels = listToReorder,
            showChannelNumbers = showChannelNumbers,
            onSaveOrder = onSaveFavoriteOrder,
            onDismiss = { showReorderFavoritesDialog = false }
        )
    }

    longPressedCategory?.let { category ->
        val canHide = category !in SMART_LIVE_CATEGORIES && onHideCategory != null
        LiveCategoryQuickActionsDialog(
            category = category,
            canHide = canHide,
            onHideCategory = { cat -> onHideCategory?.invoke(cat) },
            onManageCategories = onManageCategories,
            onOpenSort = { showSortDialog = true },
            onDismiss = { longPressedCategory = null }
        )
    }

    longPressedChannel?.let { channel ->
        val isInFavoritesView = selectedCategory == "Favorites"
        val favList = favoriteChannels.ifEmpty { channels.filter { it.isFavorite } }
        val favIdx = favList.indexOfFirst { it.id == channel.id }
        ChannelQuickActionsDialog(
            channel = channel,
            onToggleFavorite = { onToggleFavorite(channel) },
            onWatchLive = { openFullscreenDirect(channel) },
            onPreviewChannel = if (supportsLivePreview && previewChannel?.id != channel.id) {
                { onStartPreview(channel) }
            } else null,
            onOpenCatchup = if (channel.catchupDays > 0) ({ onOpenCatchup(channel) }) else null,
            onMoveFavoriteUp = if (channel.isFavorite && isInFavoritesView && favIdx > 0) {
                { onMoveFavoriteChannel(channel.id, -1) }
            } else null,
            onMoveFavoriteDown = if (channel.isFavorite && isInFavoritesView && favIdx in 0 until favList.lastIndex) {
                { onMoveFavoriteChannel(channel.id, 1) }
            } else null,
            onOpenReorderFavorites = if (channel.isFavorite && favList.size > 1) {
                { showReorderFavoritesDialog = true }
            } else null,
            onHideCategory = onHideCategory,
            onJumpToNow = if (isGridMode && epgGridShiftHours != 0) onJumpEpgGridToNow else null,
            onDismiss = { longPressedChannel = null }
        )
    }

    if (catchupChannel != null) {
        CatchupProgramsDialog(
            channel = catchupChannel,
            programs = catchupPrograms,
            isLoading = isLoadingCatchup,
            onWatchLive = {
                onDismissCatchup()
                openFullscreenDirect(catchupChannel)
            },
            onSelectProgram = { program ->
                onPlayCatchupProgram(catchupChannel, program)
            },
            onDismiss = onDismissCatchup
        )
    }
}

@Composable
private fun ChannelCard(
    channel: ChannelEntity,
    nowNext: ChannelNowNext?,
    isTv: Boolean = false,
    showChannelNumbers: Boolean = true,
    isPreviewing: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenCatchup: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val currentProg = nowNext?.current
    val nextProg = nowNext?.next
    val nowMs = System.currentTimeMillis()
    val progress = if (currentProg != null && currentProg.endTimeMs > currentProg.startTimeMs) {
        ((nowMs - currentProg.startTimeMs).toFloat() / (currentProg.endTimeMs - currentProg.startTimeMs).toFloat())
            .coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPreviewing) PeachyColors.PeachPrimary.copy(alpha = 0.12f) else PeachyColors.SurfaceDark
        ),
        border = if (isPreviewing) BorderStroke(1.6.dp, PeachyColors.PeachPrimary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(16.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(PeachyColors.SurfaceElevated, PeachyColors.SurfaceHighlight)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!channel.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = channel.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    } else {
                        Text(
                            text = channel.name.take(2).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = PeachyColors.PeachPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showChannelNumbers) {
                            Text(
                                text = "#${channel.channelNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.PeachPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = channel.groupTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = PeachyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = PeachyColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isTv) {
                    Box(
                        modifier = Modifier.padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (channel.isFavorite) "Favorite" else null,
                            tint = if (channel.isFavorite) PeachyColors.AmberStar else PeachyColors.TextSecondary.copy(alpha = 0.5f)
                        )
                    }
                } else {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (channel.isFavorite) PeachyColors.AmberStar else PeachyColors.TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (currentProg != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(PeachyColors.LiveEmerald)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = currentProg.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeFmt.format(Date(currentProg.endTimeMs)),
                        style = MaterialTheme.typography.labelMedium,
                        color = PeachyColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = PeachyColors.PeachPrimary,
                    trackColor = PeachyColors.SurfaceHighlight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                if (nextProg != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Next (${timeFmt.format(Date(nextProg.startTimeMs))}): ${nextProg.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Live stream available",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary
                    )
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play",
                        tint = PeachyColors.PeachPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (isPreviewing || channel.catchupDays > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isPreviewing && channel.catchupDays > 0) {
                        Arrangement.SpaceBetween
                    } else if (isPreviewing) {
                        Arrangement.Start
                    } else {
                        Arrangement.End
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPreviewing) {
                        Surface(
                            color = PeachyColors.PeachPrimary.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.55f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(PeachyColors.LiveRed)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isTv) "Previewing • Press OK again" else "Previewing • Tap again for fullscreen",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PeachyColors.PeachSoft,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (channel.catchupDays > 0) {
                        Surface(
                            color = PeachyColors.PeachPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.4f)),
                            modifier = if (isTv) {
                                Modifier
                            } else {
                                Modifier
                                    .tvFocusHighlight(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenCatchup)
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Replay,
                                    contentDescription = "Catch-Up",
                                    tint = PeachyColors.PeachPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Catch-Up • ${channel.catchupDays}d",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.PeachPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatchupProgramsDialog(
    channel: ChannelEntity,
    programs: List<CatchupProgram>,
    isLoading: Boolean,
    onWatchLive: () -> Unit,
    onSelectProgram: (CatchupProgram) -> Unit,
    onDismiss: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val dayKeyFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val dayLabelFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.US) }

    val groupedByDay = remember(programs) {
        val nowCal = Calendar.getInstance()
        val todayKey = dayKeyFmt.format(nowCal.time)
        nowCal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayKey = dayKeyFmt.format(nowCal.time)

        val buckets = LinkedHashMap<String, Pair<String, MutableList<CatchupProgram>>>()
        for (prog in programs) {
            val d = Date(prog.startTimeMs)
            val key = dayKeyFmt.format(d)
            val label = when (key) {
                todayKey -> "Today"
                yesterdayKey -> "Yesterday"
                else -> dayLabelFmt.format(d)
            }
            val entry = buckets.getOrPut(key) { label to mutableListOf() }
            entry.second.add(prog)
        }
        buckets.entries.map { Triple(it.key, it.value.first, it.value.second.toList()) }
    }

    var selectedDayKey by remember(groupedByDay) {
        mutableStateOf(groupedByDay.firstOrNull()?.first.orEmpty())
    }
    val visiblePrograms = remember(groupedByDay, selectedDayKey) {
        groupedByDay.firstOrNull { it.first == selectedDayKey }?.third
            ?: groupedByDay.firstOrNull()?.third
            ?: emptyList()
    }
    val isSyntheticGuide = remember(programs) { programs.isNotEmpty() && programs.all { it.isSyntheticSlot } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = PeachyColors.SurfaceDark,
            border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.84f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PeachyColors.SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!channel.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = channel.logoUrl,
                                contentDescription = channel.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(4.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = null,
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = PeachyColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Catch-Up Archive • Up to ${channel.catchupDays} ${if (channel.catchupDays == 1) "day" else "days"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PeachyColors.PeachPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = onWatchLive,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Text("Live", style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = PeachyColors.TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = PeachyColors.BorderSubtle)
                Spacer(modifier = Modifier.height(10.dp))

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = PeachyColors.PeachPrimary)
                                Text(
                                    text = "Loading catch-up guide...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PeachyColors.TextSecondary
                                )
                            }
                        }
                    }

                    groupedByDay.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.Replay,
                                    contentDescription = null,
                                    tint = PeachyColors.TextSecondary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No archived programs available",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PeachyColors.TextPrimary
                                )
                                Text(
                                    text = "Your provider did not report catch-up listings for this channel.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PeachyColors.TextSecondary
                                )
                            }
                        }
                    }

                    else -> {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(groupedByDay, key = { it.first }) { (dayKey, dayLabel, list) ->
                                val selected = dayKey == selectedDayKey
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedDayKey = dayKey },
                                    label = { Text("$dayLabel (${list.size})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = PeachyColors.SurfaceElevated,
                                        labelColor = PeachyColors.TextSecondary,
                                        selectedContainerColor = PeachyColors.PeachPrimary,
                                        selectedLabelColor = PeachyColors.OnPrimary
                                    ),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                )
                            }
                        }

                        if (isSyntheticGuide) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = PeachyColors.SurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No past EPG schedule found for this channel — choose any hourly replay block below.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(visiblePrograms, key = { it.id }) { program ->
                                val durationMin = ((program.endTimeMs - program.startTimeMs) / 60_000L).coerceAtLeast(1L)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = PeachyColors.SurfaceElevated,
                                    border = if (program.isNowPlaying) {
                                        BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.5f))
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusHighlight(RoundedCornerShape(14.dp))
                                        .clickable { onSelectProgram(program) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "${timeFmt.format(Date(program.startTimeMs))} – ${timeFmt.format(Date(program.endTimeMs))}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = PeachyColors.PeachPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${durationMin}m",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PeachyColors.TextSecondary
                                                )
                                                if (program.isNowPlaying) {
                                                    Surface(
                                                        color = PeachyColors.LiveEmerald.copy(alpha = 0.2f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "Watch from start",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = PeachyColors.LiveEmerald,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = program.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PeachyColors.TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (program.description.isNotBlank() && !program.isSyntheticSlot) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = program.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = PeachyColors.TextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(PeachyColors.PeachPrimary.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = "Play Catch-Up",
                                                tint = PeachyColors.PeachPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
