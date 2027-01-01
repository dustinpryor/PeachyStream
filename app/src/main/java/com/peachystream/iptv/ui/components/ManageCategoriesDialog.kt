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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.peachystream.iptv.data.local.CategoryScope
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageCategoriesDialog(
    scope: CategoryScope,
    allCategories: List<String>,
    hiddenCategories: Set<String>,
    onToggleHidden: (categoryName: String, hidden: Boolean) -> Unit,
    onHideCategories: (List<String>) -> Unit,
    onShowCategories: (List<String>) -> Unit,
    onShowAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredCategories = remember(allCategories, searchQuery) {
        if (searchQuery.isBlank()) {
            allCategories
        } else {
            allCategories.filter { it.contains(searchQuery.trim(), ignoreCase = true) }
        }
    }

    val hiddenCount = remember(allCategories, hiddenCategories) {
        allCategories.count { it in hiddenCategories }
    }
    val visibleCount = (allCategories.size - hiddenCount).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter categories (e.g. UK, Sports)...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (filteredCategories.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (searchQuery.isBlank()) onShowAll()
                                else onShowCategories(filteredCategories)
                            },
                            shape = RoundedCornerShape(10.dp)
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
                            onClick = { onHideCategories(filteredCategories) },
                            shape = RoundedCornerShape(10.dp)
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
                        items(filteredCategories, key = { it }) { category ->
                            val isVisible = category !in hiddenCategories
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isVisible) PeachyColors.SurfaceElevated else PeachyColors.ObsidianBg.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusHighlight(RoundedCornerShape(12.dp))
                                    .clickable { onToggleHidden(category, isVisible) }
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
                                    Switch(
                                        checked = isVisible,
                                        onCheckedChange = { nowVisible -> onToggleHidden(category, !nowVisible) },
                                        colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = PeachyColors.PeachPrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}
