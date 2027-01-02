package com.peachystream.iptv.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsHubOrganizer
import com.peachystream.iptv.data.sports.SportsLeague
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class QuickActionOption(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color? = null,
    val supportingText: String? = null,
    val onClick: () -> Unit
)

/**
 * Shared press-and-hold action sheet designed for both touch (mobile/tablet) and D-pad (Android TV).
 */
@Composable
fun QuickActionMenuDialog(
    title: String,
    subtitle: String = "",
    options: List<QuickActionOption>,
    onDismiss: () -> Unit
) {
    val firstOptionFocusRequester = remember { FocusRequester() }
    LaunchedEffect(options.size) {
        if (options.isNotEmpty()) {
            delay(50)
            runCatching { firstOptionFocusRequester.requestFocus() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.guardDialogInitialSelectKey(),
        containerColor = PeachyColors.SurfaceElevated,
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEachIndexed { idx, option ->
                    Surface(
                        color = PeachyColors.SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (idx == 0) Modifier.focusRequester(firstOptionFocusRequester) else Modifier
                            )
                            .tvFocusHighlight(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                option.onClick()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                tint = option.tint ?: PeachyColors.PeachPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PeachyColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!option.supportingText.isNullOrBlank()) {
                                    Text(
                                        text = option.supportingText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PeachyColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
            ) {
                Text("Cancel", color = PeachyColors.TextSecondary)
            }
        }
    )
}

@Composable
fun ChannelQuickActionsDialog(
    channel: ChannelEntity,
    onToggleFavorite: () -> Unit,
    onWatchLive: () -> Unit,
    onPreviewChannel: (() -> Unit)? = null,
    onOpenCatchup: (() -> Unit)? = null,
    onMoveFavoriteUp: (() -> Unit)? = null,
    onMoveFavoriteDown: (() -> Unit)? = null,
    onOpenReorderFavorites: (() -> Unit)? = null,
    onHideCategory: ((String) -> Unit)? = null,
    onJumpToNow: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val options = buildList {
        add(
            QuickActionOption(
                id = "toggle_favorite",
                label = if (channel.isFavorite) "Remove from Favorites" else "Add to Favorites",
                icon = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                tint = PeachyColors.AmberStar,
                onClick = onToggleFavorite
            )
        )
        add(
            QuickActionOption(
                id = "watch_live",
                label = "Watch Live",
                icon = Icons.Filled.PlayArrow,
                tint = PeachyColors.PeachPrimary,
                onClick = onWatchLive
            )
        )
        if (onPreviewChannel != null) {
            add(
                QuickActionOption(
                    id = "preview_channel",
                    label = "Show Mini Preview",
                    icon = Icons.Filled.Preview,
                    tint = PeachyColors.PeachSoft,
                    onClick = onPreviewChannel
                )
            )
        }
        if (channel.isFavorite && onMoveFavoriteUp != null) {
            add(
                QuickActionOption(
                    id = "move_fav_up",
                    label = "Move Up in Favorites",
                    supportingText = "Shift earlier in your custom Favorites order",
                    icon = Icons.AutoMirrored.Filled.Sort,
                    tint = PeachyColors.AmberStar,
                    onClick = onMoveFavoriteUp
                )
            )
        }
        if (channel.isFavorite && onMoveFavoriteDown != null) {
            add(
                QuickActionOption(
                    id = "move_fav_down",
                    label = "Move Down in Favorites",
                    supportingText = "Shift later in your custom Favorites order",
                    icon = Icons.AutoMirrored.Filled.Sort,
                    tint = PeachyColors.AmberStar,
                    onClick = onMoveFavoriteDown
                )
            )
        }
        if (channel.isFavorite && onOpenReorderFavorites != null) {
            add(
                QuickActionOption(
                    id = "reorder_favorites",
                    label = "Reorder Favorites List",
                    supportingText = "Arrange your favorite channels in any order",
                    icon = Icons.Filled.Tune,
                    tint = PeachyColors.PeachPrimary,
                    onClick = onOpenReorderFavorites
                )
            )
        }
        if (channel.catchupDays > 0 && onOpenCatchup != null) {
            add(
                QuickActionOption(
                    id = "catchup",
                    label = "Catch-Up Replay",
                    supportingText = "${channel.catchupDays}-day TV archive",
                    icon = Icons.Filled.Replay,
                    tint = PeachyColors.PeachSoft,
                    onClick = onOpenCatchup
                )
            )
        }
        if (onHideCategory != null && channel.groupTitle.isNotBlank()) {
            add(
                QuickActionOption(
                    id = "hide_category",
                    label = "Hide \"${channel.groupTitle}\"",
                    supportingText = "Hide this category from Live TV",
                    icon = Icons.Filled.VisibilityOff,
                    tint = PeachyColors.TextSecondary,
                    onClick = { onHideCategory(channel.groupTitle) }
                )
            )
        }
        if (onJumpToNow != null) {
            add(
                QuickActionOption(
                    id = "jump_now",
                    label = "Jump Timeline to Now",
                    icon = Icons.Filled.Schedule,
                    tint = PeachyColors.PeachPrimary,
                    onClick = onJumpToNow
                )
            )
        }
    }

    QuickActionMenuDialog(
        title = channel.name,
        subtitle = channel.groupTitle,
        options = options,
        onDismiss = onDismiss
    )
}

@Composable
fun EpgProgramQuickActionsDialog(
    channel: ChannelEntity,
    program: EpgProgramEntity,
    canCatchup: Boolean,
    showJumpToNow: Boolean,
    onToggleFavorite: () -> Unit,
    onWatchLiveFullscreen: () -> Unit,
    onPlayCatchup: (() -> Unit)? = null,
    onShowDetails: () -> Unit,
    onOpenCatchupArchive: (() -> Unit)? = null,
    onHideCategory: ((String) -> Unit)? = null,
    onJumpToNow: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val options = buildList {
        add(
            QuickActionOption(
                id = "toggle_favorite",
                label = if (channel.isFavorite) "Remove from Favorites" else "Add to Favorites",
                icon = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                tint = PeachyColors.AmberStar,
                onClick = onToggleFavorite
            )
        )
        add(
            QuickActionOption(
                id = "watch_live_fullscreen",
                label = "Watch ${channel.name} Live (Full Screen)",
                icon = Icons.Filled.PlayArrow,
                tint = PeachyColors.PeachPrimary,
                onClick = onWatchLiveFullscreen
            )
        )
        if (canCatchup && onPlayCatchup != null) {
            add(
                QuickActionOption(
                    id = "play_catchup",
                    label = "Play Catch-Up Replay",
                    supportingText = "Watch this airing from start",
                    icon = Icons.Filled.Replay,
                    tint = PeachyColors.PeachSoft,
                    onClick = onPlayCatchup
                )
            )
        }
        add(
            QuickActionOption(
                id = "program_details",
                label = "Program Details & Info",
                icon = Icons.Filled.Info,
                tint = PeachyColors.PeachSoft,
                onClick = onShowDetails
            )
        )
        if (channel.catchupDays > 0 && onOpenCatchupArchive != null) {
            add(
                QuickActionOption(
                    id = "catchup_archive",
                    label = "Channel Catch-Up Archive",
                    supportingText = "${channel.catchupDays}-day archive",
                    icon = Icons.Filled.History,
                    tint = PeachyColors.PeachSoft,
                    onClick = onOpenCatchupArchive
                )
            )
        }
        if (onHideCategory != null && channel.groupTitle.isNotBlank()) {
            add(
                QuickActionOption(
                    id = "hide_category",
                    label = "Hide \"${channel.groupTitle}\"",
                    supportingText = "Hide this category from Live TV",
                    icon = Icons.Filled.VisibilityOff,
                    tint = PeachyColors.TextSecondary,
                    onClick = { onHideCategory(channel.groupTitle) }
                )
            )
        }
        if (showJumpToNow && onJumpToNow != null) {
            add(
                QuickActionOption(
                    id = "jump_now",
                    label = "Jump Timeline to Now",
                    icon = Icons.Filled.Schedule,
                    tint = PeachyColors.PeachPrimary,
                    onClick = onJumpToNow
                )
            )
        }
    }

    QuickActionMenuDialog(
        title = program.title,
        subtitle = "${channel.name} • ${timeFmt.format(Date(program.startTimeMs))} – ${timeFmt.format(Date(program.endTimeMs))}",
        options = options,
        onDismiss = onDismiss
    )
}

@Composable
fun LiveCategoryQuickActionsDialog(
    category: String,
    canHide: Boolean,
    onHideCategory: (String) -> Unit,
    onManageCategories: () -> Unit,
    onOpenSort: () -> Unit,
    onDismiss: () -> Unit
) {
    val options = buildList {
        if (canHide) {
            add(
                QuickActionOption(
                    id = "hide_category",
                    label = "Hide \"$category\"",
                    supportingText = "Remove from Live TV sidebar",
                    icon = Icons.Filled.VisibilityOff,
                    tint = PeachyColors.TextSecondary,
                    onClick = { onHideCategory(category) }
                )
            )
        }
        add(
            QuickActionOption(
                id = "manage_categories",
                label = "Manage Hidden Categories",
                icon = Icons.Filled.VisibilityOff,
                tint = PeachyColors.PeachSoft,
                onClick = onManageCategories
            )
        )
        add(
            QuickActionOption(
                id = "sort_channels",
                label = "Sort Channels",
                icon = Icons.AutoMirrored.Filled.Sort,
                tint = PeachyColors.PeachPrimary,
                onClick = onOpenSort
            )
        )
    }

    QuickActionMenuDialog(
        title = category,
        subtitle = "Live TV Category",
        options = options,
        onDismiss = onDismiss
    )
}

@Composable
fun VodQuickActionsDialog(
    item: VodItemEntity,
    onToggleFavorite: () -> Unit,
    onOpenDetails: () -> Unit,
    onPlayMovie: ((startFromBeginning: Boolean) -> Unit)? = null,
    onHideCategory: ((String) -> Unit)? = null,
    simklConnected: Boolean = false,
    simklStatusLabel: String? = null,
    simklIsWatched: Boolean = false,
    onOpenSimklWatchlist: (() -> Unit)? = null,
    onToggleSimklMovieWatched: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isMovie = item.vodType == VodType.MOVIE.name
    val resumeMs = if (isMovie) {
        com.peachystream.iptv.player.VodResumeHelper.effectiveResumeMs(item.resumePositionMs, item.durationMs)
    } else {
        0L
    }
    val canResume = resumeMs > 0L
    val subtitle = listOf(
        if (isMovie) "Movie" else "TV Show",
        item.releaseYear,
        item.categoryName
    ).filter { it.isNotBlank() }.joinToString(" • ")

    val options = buildList {
        add(
            QuickActionOption(
                id = "toggle_favorite",
                label = if (item.isFavorite) "Remove from Favorites" else "Add to Favorites",
                icon = if (item.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                tint = PeachyColors.AmberStar,
                onClick = onToggleFavorite
            )
        )
        if (simklConnected && onOpenSimklWatchlist != null) {
            add(
                QuickActionOption(
                    id = "simkl_watchlist",
                    label = if (!simklStatusLabel.isNullOrBlank()) {
                        "Simkl: $simklStatusLabel"
                    } else {
                        "Add to Simkl Watchlist"
                    },
                    supportingText = "Powered by Simkl • Separate from local Favorites",
                    icon = Icons.Filled.Bookmark,
                    tint = PeachyColors.PeachPrimary,
                    onClick = onOpenSimklWatchlist
                )
            )
        }
        if (simklConnected && isMovie && onToggleSimklMovieWatched != null) {
            add(
                QuickActionOption(
                    id = "simkl_movie_watched",
                    label = if (simklIsWatched) "Mark Unwatched on Simkl" else "Mark Watched on Simkl",
                    icon = Icons.Filled.CheckCircle,
                    tint = PeachyColors.LiveEmerald,
                    onClick = { onToggleSimklMovieWatched(!simklIsWatched) }
                )
            )
        }
        if (isMovie && onPlayMovie != null) {
            add(
                QuickActionOption(
                    id = "play_movie",
                    label = if (canResume) {
                        "Resume Movie (${com.peachystream.iptv.player.VodResumeHelper.formatTimestamp(resumeMs)})"
                    } else {
                        "Play Now"
                    },
                    icon = Icons.Filled.PlayArrow,
                    tint = PeachyColors.PeachPrimary,
                    onClick = { onPlayMovie(false) }
                )
            )
            if (canResume) {
                add(
                    QuickActionOption(
                        id = "restart_movie",
                        label = "Start Over from Beginning",
                        icon = Icons.Filled.Replay,
                        tint = PeachyColors.PeachSoft,
                        onClick = { onPlayMovie(true) }
                    )
                )
            }
        }
        add(
            QuickActionOption(
                id = "details",
                label = if (isMovie) "Details & Cast" else "Seasons & Episodes",
                icon = Icons.Filled.Info,
                tint = PeachyColors.PeachSoft,
                onClick = onOpenDetails
            )
        )
        if (onHideCategory != null && item.categoryName.isNotBlank()) {
            add(
                QuickActionOption(
                    id = "hide_category",
                    label = "Hide \"${item.categoryName}\"",
                    supportingText = "Hide this category from ${if (isMovie) "Movies" else "Shows"}",
                    icon = Icons.Filled.VisibilityOff,
                    tint = PeachyColors.TextSecondary,
                    onClick = { onHideCategory(item.categoryName) }
                )
            )
        }
    }

    QuickActionMenuDialog(
        title = item.name,
        subtitle = subtitle,
        options = options,
        onDismiss = onDismiss
    )
}

@Composable
fun EpisodeQuickActionsDialog(
    episodeTitle: String,
    seasonEpisodeCode: String,
    resumePositionMs: Long,
    durationMs: Long,
    simklConnected: Boolean = false,
    simklEpisodeWatched: Boolean = false,
    onToggleSimklEpisodeWatched: ((Boolean) -> Unit)? = null,
    onResume: () -> Unit,
    onStartOver: () -> Unit,
    onDismiss: () -> Unit
) {
    val resumeMs = com.peachystream.iptv.player.VodResumeHelper.effectiveResumeMs(resumePositionMs, durationMs)
    val canResume = resumeMs > 0L
    val options = buildList {
        add(
            QuickActionOption(
                id = "play_episode",
                label = if (canResume) {
                    "Resume at ${com.peachystream.iptv.player.VodResumeHelper.formatTimestamp(resumeMs)}"
                } else {
                    "Play Episode"
                },
                icon = Icons.Filled.PlayArrow,
                tint = PeachyColors.PeachPrimary,
                onClick = onResume
            )
        )
        add(
            QuickActionOption(
                id = "restart_episode",
                label = "Start Over from Beginning",
                supportingText = "Play from 00:00",
                icon = Icons.Filled.Replay,
                tint = PeachyColors.PeachSoft,
                onClick = onStartOver
            )
        )
        if (simklConnected && onToggleSimklEpisodeWatched != null) {
            add(
                QuickActionOption(
                    id = "simkl_episode_watched",
                    label = if (simklEpisodeWatched) "Mark Unwatched on Simkl" else "Mark Watched on Simkl",
                    supportingText = "Powered by Simkl",
                    icon = Icons.Filled.CheckCircle,
                    tint = PeachyColors.LiveEmerald,
                    onClick = { onToggleSimklEpisodeWatched(!simklEpisodeWatched) }
                )
            )
        }
    }

    QuickActionMenuDialog(
        title = "$seasonEpisodeCode • $episodeTitle",
        subtitle = if (canResume) "Continue watching or start over" else "Episode playback",
        options = options,
        onDismiss = onDismiss
    )
}

@Composable
fun SportsGameQuickActionsDialog(
    item: SportGameWithChannels,
    favoriteTeams: Set<String>,
    favoriteLeagues: Set<String>,
    onWatchPrimary: ((ChannelEntity) -> Unit)? = null,
    onOpenChannelPicker: () -> Unit,
    onToggleFavoriteTeam: ((String) -> Unit)? = null,
    onToggleFavoriteLeague: ((SportsLeague, Boolean) -> Unit)? = null,
    onHideLeague: ((SportsLeague) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val game = item.game
    val primary = item.primaryChannel
    val isFavLeague = game.league.name in favoriteLeagues
    val awayKey = game.awayFullName.ifBlank { game.awayTeam }
    val homeKey = game.homeFullName.ifBlank { game.homeTeam }
    val isAwayFav = awayKey.isNotBlank() && favoriteTeams.any {
        it.equals(awayKey, ignoreCase = true) || it.equals(game.awayTeam, ignoreCase = true)
    }
    val isHomeFav = homeKey.isNotBlank() && favoriteTeams.any {
        it.equals(homeKey, ignoreCase = true) || it.equals(game.homeTeam, ignoreCase = true)
    }

    val options = buildList {
        if (primary != null && onWatchPrimary != null) {
            add(
                QuickActionOption(
                    id = "watch_primary",
                    label = "Watch on ${primary.channel.name}",
                    icon = Icons.Filled.PlayArrow,
                    tint = PeachyColors.PeachPrimary,
                    onClick = { onWatchPrimary(primary.channel) }
                )
            )
        }
        add(
            QuickActionOption(
                id = "pick_channel",
                label = "Pick or Pin Channel",
                supportingText = if (item.matchedChannels.isNotEmpty()) "${item.matchedChannels.size} matched channels" else "Search your playlist",
                icon = Icons.Filled.Tune,
                tint = PeachyColors.PeachSoft,
                onClick = onOpenChannelPicker
            )
        )
        if (onToggleFavoriteTeam != null && awayKey.isNotBlank()) {
            add(
                QuickActionOption(
                    id = "fav_away",
                    label = if (isAwayFav) "Unfavorite ${game.awayTeam}" else "Favorite ${game.awayTeam}",
                    icon = if (isAwayFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    tint = PeachyColors.AmberStar,
                    onClick = {
                        val existing = favoriteTeams.firstOrNull {
                            it.equals(awayKey, ignoreCase = true) || it.equals(game.awayTeam, ignoreCase = true)
                        }
                        onToggleFavoriteTeam(existing ?: awayKey)
                    }
                )
            )
        }
        if (onToggleFavoriteTeam != null && homeKey.isNotBlank() && !homeKey.equals(awayKey, ignoreCase = true)) {
            add(
                QuickActionOption(
                    id = "fav_home",
                    label = if (isHomeFav) "Unfavorite ${game.homeTeam}" else "Favorite ${game.homeTeam}",
                    icon = if (isHomeFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    tint = PeachyColors.AmberStar,
                    onClick = {
                        val existing = favoriteTeams.firstOrNull {
                            it.equals(homeKey, ignoreCase = true) || it.equals(game.homeTeam, ignoreCase = true)
                        }
                        onToggleFavoriteTeam(existing ?: homeKey)
                    }
                )
            )
        }
        if (onToggleFavoriteLeague != null) {
            add(
                QuickActionOption(
                    id = "fav_league",
                    label = if (isFavLeague) "Unfavorite ${game.league.displayName}" else "Favorite ${game.league.displayName}",
                    icon = Icons.Filled.EmojiEvents,
                    tint = PeachyColors.AmberStar,
                    onClick = { onToggleFavoriteLeague(game.league, !isFavLeague) }
                )
            )
        }
        if (onHideLeague != null) {
            add(
                QuickActionOption(
                    id = "hide_league",
                    label = "Hide ${game.league.displayName}",
                    supportingText = "Re-enable anytime in Sports Hub settings",
                    icon = Icons.Filled.VisibilityOff,
                    tint = PeachyColors.TextSecondary,
                    onClick = { onHideLeague(game.league) }
                )
            )
        }
    }

    QuickActionMenuDialog(
        title = "${game.awayTeam} vs ${game.homeTeam}",
        subtitle = "${game.league.displayName} • ${game.statusDetail}",
        options = options,
        onDismiss = onDismiss
    )
}

@Composable
fun <T> SortOrderDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PeachyColors.SurfaceElevated,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PeachyColors.TextPrimary
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                options.forEach { (value, label) ->
                    val isSelected = value == selected
                    Surface(
                        color = if (isSelected) PeachyColors.PeachPrimary.copy(alpha = 0.2f) else PeachyColors.SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusHighlight(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(value)
                                onDismiss()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) PeachyColors.PeachPrimary else PeachyColors.TextPrimary
                            )
                            if (isSelected) {
                                Text(
                                    text = "✓",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachyColors.PeachPrimary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PeachyColors.TextSecondary)
            }
        }
    )
}

@Composable
fun ActorQuickActionsDialog(
    actorName: String,
    characterName: String,
    onViewAllTitles: () -> Unit,
    onViewMoviesOnly: () -> Unit,
    onViewShowsOnly: () -> Unit,
    onSearchLibrary: (() -> Unit)? = null,
    onCopyName: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val options = buildList {
        add(
            QuickActionOption(
                id = "all_titles",
                label = "View Movies & Shows",
                supportingText = "Open full filmography",
                icon = Icons.Filled.Person,
                tint = PeachyColors.PeachPrimary,
                onClick = onViewAllTitles
            )
        )
        add(
            QuickActionOption(
                id = "movies_only",
                label = "View Movies Only",
                icon = Icons.Filled.Movie,
                tint = PeachyColors.PeachSoft,
                onClick = onViewMoviesOnly
            )
        )
        add(
            QuickActionOption(
                id = "shows_only",
                label = "View TV Shows Only",
                icon = Icons.Filled.Tv,
                tint = PeachyColors.PeachSoft,
                onClick = onViewShowsOnly
            )
        )
        if (onSearchLibrary != null) {
            add(
                QuickActionOption(
                    id = "search_library",
                    label = "Search Library for \"$actorName\"",
                    supportingText = "Find matching channels, movies & shows",
                    icon = Icons.Filled.Search,
                    tint = PeachyColors.PeachPrimary,
                    onClick = onSearchLibrary
                )
            )
        }
        if (onCopyName != null) {
            add(
                QuickActionOption(
                    id = "copy_name",
                    label = "Copy Actor Name",
                    icon = Icons.Filled.ContentCopy,
                    tint = PeachyColors.TextSecondary,
                    onClick = onCopyName
                )
            )
        }
    }

    QuickActionMenuDialog(
        title = actorName,
        subtitle = if (characterName.isNotBlank()) "as $characterName" else "Cast & Actor",
        options = options,
        onDismiss = onDismiss
    )
}
