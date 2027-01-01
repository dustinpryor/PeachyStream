package com.peachystream.iptv.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.player.LivePreviewPolicy
import com.peachystream.iptv.ui.ChannelNowNext
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Tablet & Android TV top live channel preview card displaying the live stream via a single
 * stable [PlayerView] alongside real-time EPG program metadata and quick actions.
 */
@OptIn(UnstableApi::class)
@Composable
fun LiveChannelPreviewPanel(
    channel: ChannelEntity,
    nowNext: ChannelNowNext?,
    isBuffering: Boolean,
    isMuted: Boolean,
    errorText: String?,
    panelHeight: Dp,
    onAttachPlayerView: (PlayerView) -> Unit,
    onDetachPlayerView: (PlayerView?) -> Unit,
    onOpenFullscreen: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenCatchup: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    var nowMs by remember(channel.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var viewRef by remember { mutableStateOf<PlayerView?>(null) }

    LaunchedEffect(channel.id) {
        nowMs = System.currentTimeMillis()
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onDetachPlayerView(viewRef)
        }
    }

    val currentProg = nowNext?.current
    val nextProg = nowNext?.next
    val progress = if (currentProg != null && currentProg.endTimeMs > currentProg.startTimeMs) {
        ((nowMs - currentProg.startTimeMs).toFloat() / (currentProg.endTimeMs - currentProg.startTimeMs).toFloat())
            .coerceIn(0f, 1f)
    } else {
        0f
    }
    val remainingLabel = if (currentProg != null) {
        LivePreviewPolicy.formatRemainingMinutes(nowMs, currentProg.endTimeMs)
    } else {
        ""
    }
    val compactMode = panelHeight < 165.dp

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PeachyColors.SurfaceDark,
        border = BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .height(panelHeight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Single stable 16:9 PlayerView viewport (never keyed by channel.id to avoid flash)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                    .tvFocusHighlight(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenFullscreen)
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            setKeepContentOnPlayerReset(true)
                            viewRef = this
                            onAttachPlayerView(this)
                        }
                    },
                    update = { view ->
                        viewRef = view
                        onAttachPlayerView(view)
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left LIVE pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(PeachyColors.LiveRed)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                if (isBuffering && errorText == null) {
                    CircularProgressIndicator(
                        color = PeachyColors.PeachPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier
                            .size(28.dp)
                            .align(Alignment.Center)
                    )
                }

                if (errorText != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(
                                onClick = onRetry,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachyColors.PeachPrimary
                                )
                            }
                        }
                    }
                }

                // Bottom-right Fullscreen cue
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = "Fullscreen",
                            tint = PeachyColors.PeachPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Fullscreen",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Right: Channel Header, EPG Now/Next Details & Quick Actions
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Row 1: Channel identity + icon actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (compactMode) 28.dp else 32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(PeachyColors.SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!channel.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = channel.logoUrl,
                                contentDescription = channel.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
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

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "#${channel.channelNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.PeachPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = PeachyColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (channel.groupTitle.isNotBlank()) {
                                Surface(
                                    color = PeachyColors.SurfaceElevated,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = channel.groupTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PeachyColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(30.dp)
                                .tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                                tint = if (isMuted) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .size(30.dp)
                                .tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Toggle Favorite",
                                tint = if (channel.isFavorite) PeachyColors.AmberStar else PeachyColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (channel.catchupDays > 0) {
                            IconButton(
                                onClick = onOpenCatchup,
                                modifier = Modifier
                                    .size(30.dp)
                                    .tvFocusHighlight(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Replay,
                                    contentDescription = "Catch-Up",
                                    tint = PeachyColors.PeachPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(30.dp)
                                .tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Preview",
                                tint = PeachyColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Middle: EPG program metadata
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (compactMode) 3.dp else 4.dp)
                ) {
                    if (currentProg != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(PeachyColors.LiveEmerald)
                            )
                            Text(
                                text = currentProg.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PeachyColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${timeFmt.format(Date(currentProg.startTimeMs))} – ${timeFmt.format(Date(currentProg.endTimeMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.TextSecondary,
                                maxLines = 1
                            )
                            if (remainingLabel.isNotBlank()) {
                                Surface(
                                    color = PeachyColors.PeachPrimary.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = remainingLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PeachyColors.PeachSoft,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            color = PeachyColors.PeachPrimary,
                            trackColor = PeachyColors.SurfaceHighlight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        if (currentProg.description.isNotBlank()) {
                            Text(
                                text = currentProg.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = PeachyColors.TextSecondary,
                                maxLines = if (compactMode) 1 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (nextProg != null) {
                            Text(
                                text = "Up Next (${timeFmt.format(Date(nextProg.startTimeMs))}): ${nextProg.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.PeachSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = "Live broadcast • No EPG program details available",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (nextProg != null) {
                            Text(
                                text = "Up Next (${timeFmt.format(Date(nextProg.startTimeMs))}): ${nextProg.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.PeachSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Bottom row: Primary Full Screen button + tap hint + optional Catch-Up badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenFullscreen,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PeachyColors.PeachPrimary,
                            contentColor = PeachyColors.OnPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(30.dp)
                            .tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Full Screen",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "or tap channel again",
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (channel.catchupDays > 0) {
                        Surface(
                            color = PeachyColors.PeachPrimary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .tvFocusHighlight(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenCatchup)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Replay,
                                    contentDescription = "Catch-Up",
                                    tint = PeachyColors.PeachPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Catch-Up ${channel.catchupDays}d",
                                    style = MaterialTheme.typography.labelSmall,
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
