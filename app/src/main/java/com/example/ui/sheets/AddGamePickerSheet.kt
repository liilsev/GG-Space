package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.system.InstalledAppInfo
import com.example.ui.coverArtLabel
import com.example.ui.formatPlaytime
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElevatedDeck
import com.example.ui.theme.GlassSheetTint
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.TacticalBorder

private enum class PickerFilter(val label: String) {
    ALL("All Apps"),
    GAMES("Games"),
    ADDED("In Arena")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddGamePickerSheet(
    installedApps: List<InstalledAppInfo>,
    addedPackages: Set<String>,
    isScanning: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onRefreshScan: () -> Unit,
    onToggleApp: (InstalledAppInfo, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var filter by remember { mutableStateOf(PickerFilter.ALL) }
    var selectedCoverKey by remember { mutableStateOf("sci_fi") }

    val filtered = remember(installedApps, addedPackages, searchQuery, filter) {
        installedApps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filter) {
                PickerFilter.ALL -> true
                PickerFilter.GAMES -> app.isDetectedGame
                PickerFilter.ADDED -> app.packageName in addedPackages
            }
            matchesQuery && matchesFilter
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 960.dp,
        containerColor = GlassSheetTint,
        scrimColor = Color.Black.copy(alpha = 0.48f),
        contentColor = InkPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 4.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.35f))
            )
        },
        modifier = Modifier.testTag("add_game_sheet")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .navigationBarsPadding()
        ) {
            val isWide = maxWidth >= 560.dp

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = 16.dp)
            ) {
                // Compact pinned header with Refresh + visible Close button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "ADD TO ARENA",
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${installedApps.size} installed apps • ${addedPackages.size} pinned • ${filtered.size} shown",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRefreshScan,
                            enabled = !isScanning,
                            modifier = Modifier.testTag("rescan_apps_button")
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = ElectricLime,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Rescan installed apps",
                                    tint = CyberCyan
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("picker_close_button")
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close Add to Arena",
                                tint = InkPrimary
                            )
                        }
                    }
                }

                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.65f))

                if (isWide) {
                    // Landscape / tablet two-pane layout: scrollable controls left, full-height scrollable apps right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.40f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PickerControlsContent(
                                searchQuery = searchQuery,
                                onSearchChange = onSearchChange,
                                filter = filter,
                                onFilterChange = { filter = it },
                                selectedCoverKey = selectedCoverKey,
                                onCoverKeyChange = { selectedCoverKey = it }
                            )
                        }

                        VerticalDivider(
                            color = TacticalBorder.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(bottom = 12.dp)
                        )

                        Box(
                            modifier = Modifier
                                .weight(0.60f)
                                .fillMaxHeight()
                        ) {
                            if (filtered.isEmpty()) {
                                PickerEmptyState(isScanning = isScanning)
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight()
                                        .testTag("picker_apps_list"),
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(filtered, key = { it.packageName }) { app ->
                                        PickerAppRow(
                                            app = app,
                                            isAdded = app.packageName in addedPackages,
                                            onClick = { onToggleApp(app, selectedCoverKey) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Narrow / portrait / split-screen: single unified LazyColumn so controls & apps scroll together
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("picker_apps_list"),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "picker_controls") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PickerControlsContent(
                                    searchQuery = searchQuery,
                                    onSearchChange = onSearchChange,
                                    filter = filter,
                                    onFilterChange = { filter = it },
                                    selectedCoverKey = selectedCoverKey,
                                    onCoverKeyChange = { selectedCoverKey = it }
                                )
                            }
                        }

                        if (filtered.isEmpty()) {
                            item(key = "picker_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isScanning) "Scanning installed apps…" else "No matching apps found",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkSecondary
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { it.packageName }) { app ->
                                PickerAppRow(
                                    app = app,
                                    isAdded = app.packageName in addedPackages,
                                    onClick = { onToggleApp(app, selectedCoverKey) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerControlsContent(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    filter: PickerFilter,
    onFilterChange: (PickerFilter) -> Unit,
    selectedCoverKey: String,
    onCoverKeyChange: (String) -> Unit
) {
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = {
            Text(
                "Search installed games or apps…",
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = InkSecondary) },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = InkSecondary)
                }
            }
        },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("picker_search_input"),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricLime,
            unfocusedBorderColor = TacticalBorder,
            focusedContainerColor = Color.White.copy(alpha = 0.08f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.05f)
        )
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("FILTER APPS", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PickerFilter.entries.forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { onFilterChange(f) },
                    label = { Text(f.label, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricLime.copy(alpha = 0.2f),
                        selectedLabelColor = ElectricLime,
                        containerColor = ElevatedDeck
                    )
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("NEW TILE COVER ART", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf("app_icon", "sci_fi", "tactical", "fantasy").forEach { key ->
                FilterChip(
                    selected = selectedCoverKey == key,
                    onClick = { onCoverKeyChange(key) },
                    label = { Text(coverArtLabel(key), style = MaterialTheme.typography.bodySmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyberCyan.copy(alpha = 0.2f),
                        selectedLabelColor = CyberCyan,
                        containerColor = ElevatedDeck
                    )
                )
            }
        }
    }
}

@Composable
private fun PickerEmptyState(isScanning: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isScanning) "Scanning installed apps…" else "No matching apps found",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary
        )
    }
}

@Composable
private fun PickerAppRow(
    app: InstalledAppInfo,
    isAdded: Boolean,
    onClick: () -> Unit
) {
    val iconBmp = remember(app.icon) {
        runCatching { app.icon?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("picker_app_${app.packageName}"),
        shape = RoundedCornerShape(16.dp),
        color = if (isAdded) ElectricLime.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.07f),
        border = BorderStroke(
            1.dp,
            if (isAdded) ElectricLime.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.18f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (iconBmp != null) {
                Image(
                    bitmap = iconBmp,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElevatedDeck),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = CyberCyan)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = buildString {
                    append(if (app.isDetectedGame) "Game" else "App")
                    if (app.systemUsageMs > 0L) append(" • ${formatPlaytime(app.systemUsageMs)}")
                }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isAdded) ElectricLime else ElevatedDeck
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = if (isAdded) "Added" else "Add app",
                        tint = if (isAdded) InkOnAccent else InkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isAdded) "Added" else "Add",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAdded) InkOnAccent else InkPrimary
                    )
                }
            }
        }
    }
}
