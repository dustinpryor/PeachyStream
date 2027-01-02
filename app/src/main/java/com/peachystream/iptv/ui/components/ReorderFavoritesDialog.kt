package com.peachystream.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight

/**
 * Pure helper for reordering a channel ID list safely (unit-testable).
 */
object FavoriteOrderHelper {
    fun moveItem(ids: List<Long>, fromIndex: Int, toIndex: Int): List<Long> {
        if (fromIndex !in ids.indices || toIndex !in ids.indices || fromIndex == toIndex) return ids
        val mutable = ids.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable
    }
}

/**
 * Dialog allowing users on Android TV (D-pad) and mobile/tablet (touch) to customize the exact
 * display order of their Live TV Favorites category.
 */
@Composable
fun ReorderFavoritesDialog(
    favoriteChannels: List<ChannelEntity>,
    showChannelNumbers: Boolean = true,
    onSaveOrder: (List<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    var ordered by remember(favoriteChannels) { mutableStateOf(favoriteChannels) }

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
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = PeachyColors.AmberStar,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Reorder Favorites",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PeachyColors.TextPrimary
                    )
                    Text(
                        text = "Arrange channels in your preferred order. Saved until you change it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary
                    )
                }
            }
        },
        text = {
            if (ordered.isEmpty()) {
                Text(
                    text = "You haven't added any favorite channels yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PeachyColors.TextSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(ordered, key = { _, ch -> ch.id }) { index, channel ->
                        Surface(
                            color = PeachyColors.SurfaceDark,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}.",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachyColors.PeachPrimary,
                                    modifier = Modifier.width(24.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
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
                                            fontWeight = FontWeight.Bold,
                                            color = PeachyColors.PeachPrimary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PeachyColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = buildList {
                                        if (showChannelNumbers) add("#${channel.channelNumber}")
                                        if (channel.groupTitle.isNotBlank()) add(channel.groupTitle)
                                    }.joinToString(" • ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PeachyColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val mutable = ordered.toMutableList()
                                            val item = mutable.removeAt(index)
                                            mutable.add(0, item)
                                            ordered = mutable
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .tvFocusHighlight(RoundedCornerShape(8.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerticalAlignTop,
                                        contentDescription = "Move to top",
                                        tint = if (index > 0) PeachyColors.PeachSoft else PeachyColors.TextSecondary.copy(alpha = 0.25f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val mutable = ordered.toMutableList()
                                            val item = mutable.removeAt(index)
                                            mutable.add(index - 1, item)
                                            ordered = mutable
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .tvFocusHighlight(RoundedCornerShape(8.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = "Move up",
                                        tint = if (index > 0) PeachyColors.TextPrimary else PeachyColors.TextSecondary.copy(alpha = 0.25f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < ordered.lastIndex) {
                                            val mutable = ordered.toMutableList()
                                            val item = mutable.removeAt(index)
                                            mutable.add(index + 1, item)
                                            ordered = mutable
                                        }
                                    },
                                    enabled = index < ordered.lastIndex,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .tvFocusHighlight(RoundedCornerShape(8.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDownward,
                                        contentDescription = "Move down",
                                        tint = if (index < ordered.lastIndex) PeachyColors.TextPrimary else PeachyColors.TextSecondary.copy(alpha = 0.25f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveOrder(ordered.map { it.id })
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PeachyColors.PeachPrimary,
                    contentColor = PeachyColors.OnPrimary
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
            ) {
                Text("Save Order", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
            ) {
                Text("Cancel", color = PeachyColors.TextSecondary)
            }
        }
    )
}
