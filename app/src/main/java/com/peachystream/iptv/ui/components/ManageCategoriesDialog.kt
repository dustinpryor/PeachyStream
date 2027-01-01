package com.peachystream.iptv.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.peachystream.iptv.data.local.CategoryScope
import com.peachystream.iptv.data.local.isAndroidTv
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight

/**
 * Manage (hide / show) categories for a scope.
 *
 * Performance: every toggle only mutates a local in-memory draft, so switches flip instantly
 * even on low-powered Android TV boxes. Nothing touches the database while the dialog is open;
 * all changes are committed once, in a single batched transaction, when the dialog closes
 * (Done, Back, outside tap, or the dialog leaving composition). This avoids re-running every
 * heavy channel / VOD / category query that depends on hidden categories after each toggle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageCategoriesDialog(
    scope: CategoryScope,
    allCategories: List<String>,
    hiddenCategories: Set<String>,
    onApplyChanges: (toHide: Set<String>, toShow: Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isTv = remember(context) { isAndroidTv(context) }
    var searchQuery by remember { mutableStateOf("") }
    var filterExpanded by remember { mutableStateOf(!isTv) }

    // Snapshot of what was hidden when the dialog opened, used to compute the final diff.
    val originalHidden = remember(scope) { hiddenCategories.toSet() }
    // Local draft: category name -> hidden. Only hidden entries are stored.
    val draftHidden = remember(scope) {
        mutableStateMapOf<String, Boolean>().apply { originalHidden.forEach { put(it, true) } }
    }

    val latestOnApply by rememberUpdatedState(onApplyChanges)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val committed = remember(scope) { booleanArrayOf(false) }

    fun commitChanges() {
        if (committed[0]) return
        committed[0] = true
        val nowHidden = draftHidden.filterValues { it }.keys.toSet()
        val toHide = nowHidden - originalHidden
        val toShow = originalHidden - nowHidden
        if (toHide.isNotEmpty() || toShow.isNotEmpty()) latestOnApply(toHide, toShow)
    }

    fun closeDialog() {
        commitChanges()
        latestOnDismiss()
    }

    // Safety net: still persist changes if the dialog leaves composition some other way.
    DisposableEffect(scope) {
        onDispose { commitChanges() }
    }

    val filteredCategories = remember(allCategories, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) allCategories else allCategories.filter { it.contains(q, ignoreCase = true) }
    }

    val hiddenCount by remember(allCategories) {
        derivedStateOf { allCategories.count { draftHidden[it] == true } }
    }
    val visibleCount = (allCategories.size - hiddenCount).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = { closeDialog() },
        containerColor = PeachyColors.SurfaceDark,
        title = {
            Column {
                Text(
                    text = "${scope.label} Categories",
                    style = MaterialTheme.typography.titleLarge,
                    color = PeachyColors.TextPrimary
                )
                Text(
                    text = "$visibleCount visible • $hiddenCount hidden",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PeachyColors.PeachPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filterExpanded || searchQuery.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter categories (e.g. UK, Sports)...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty() || isTv) {
                                IconButton(onClick = {
                                    if (searchQuery.isNotEmpty()) searchQuery = "" else filterExpanded = false
                                }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (filteredCategories.isNotEmpty() || isTv) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isTv && !filterExpanded && searchQuery.isEmpty()) {
                            OutlinedButton(
                                onClick = { filterExpanded = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(text = "Filter", maxLines = 1)
                            }
                        }

                        if (filteredCategories.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    if (searchQuery.isBlank()) draftHidden.clear()
                                    else filteredCategories.forEach { draftHidden.remove(it) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) "Show All" else "Show (${filteredCategories.size})",
                                    maxLines = 1
                                )
                            }

                            OutlinedButton(
                                onClick = { filteredCategories.forEach { draftHidden[it] = true } },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) "Hide All" else "Hide (${filteredCategories.size})",
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (filteredCategories.isEmpty()) {
                    Text(
                        text = if (allCategories.isEmpty()) {
                            "No categories available for ${scope.label}."
                        } else {
                            "No categories match \"$searchQuery\"."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredCategories, key = { it }, contentType = { "category" }) { category ->
                            val isVisible = draftHidden[category] != true
                            CategoryVisibilityRow(
                                category = category,
                                isVisible = isVisible,
                                onToggle = {
                                    if (isVisible) draftHidden[category] = true
                                    else draftHidden.remove(category)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { closeDialog() }) {
                Text("Done", color = PeachyColors.PeachPrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun CategoryVisibilityRow(
    category: String,
    isVisible: Boolean,
    onToggle: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (isVisible) PeachyColors.SurfaceElevated else PeachyColors.ObsidianBg.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(shape)
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                contentDescription = null,
                tint = if (isVisible) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = category,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isVisible) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isVisible) PeachyColors.TextPrimary else PeachyColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            // Display-only switch: the whole row handles the click, so each row is a single
            // D-pad focus stop on TV (no separate focus hop onto the switch).
            Switch(
                checked = isVisible,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
            )
        }
    }
}
