package com.peachystream.iptv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.vod.VodFormatVariant
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import kotlinx.coroutines.delay

/**
 * Pop-up dialog presented when playing (or selecting a version of) a grouped VOD title that has
 * multiple formats/resolutions available (e.g., 4K UHD, 1080p FHD, 720p HD, HEVC, language variants).
 */
@Composable
fun VodFormatPickerDialog(
    title: String,
    variants: List<VodFormatVariant>,
    actionLabel: String = "Choose format to play",
    onSelectVariant: (VodItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocusRequester = remember { FocusRequester() }
    LaunchedEffect(variants.size) {
        if (variants.isNotEmpty()) {
            delay(50)
            runCatching { firstFocusRequester.requestFocus() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.guardDialogInitialSelectKey(),
        containerColor = PeachyColors.SurfaceElevated,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.HighQuality,
                    contentDescription = null,
                    tint = PeachyColors.PeachPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PeachyColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$actionLabel (${variants.size} available)",
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary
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
                variants.forEachIndexed { idx, variant ->
                    val badgeColor = when {
                        variant.qualityRank >= 500 -> PeachyColors.PeachPrimary
                        variant.qualityRank >= 400 -> PeachyColors.LiveEmerald
                        variant.qualityRank >= 300 -> PeachyColors.PeachSoft
                        else -> PeachyColors.TextSecondary
                    }
                    val hasResume = variant.item.resumePositionMs >= 5_000L

                    Surface(
                        color = PeachyColors.SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (idx == 0) PeachyColors.PeachPrimary.copy(alpha = 0.45f) else PeachyColors.BorderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier)
                            .tvFocusHighlight(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onSelectVariant(variant.item)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(badgeColor.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = variant.qualityBadge,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = variant.formatDetails,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PeachyColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = variant.item.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PeachyColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hasResume) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Resume at ${formatPickerDuration(variant.item.resumePositionMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PeachyColors.PeachPrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play format",
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(20.dp)
                            )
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

private fun formatPickerDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}
