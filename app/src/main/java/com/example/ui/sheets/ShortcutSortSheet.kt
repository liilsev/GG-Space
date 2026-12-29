package com.example.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.GameShortcutId
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.GlassSheetTint
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ThermalAmber

fun shortcutIcon(id: GameShortcutId): ImageVector = when (id) {
    GameShortcutId.WLAN -> Icons.Rounded.Wifi
    GameShortcutId.BARRAGE -> Icons.Rounded.Campaign
    GameShortcutId.MACRO -> Icons.Rounded.AutoAwesome
    GameShortcutId.AI_PRELAUNCH -> Icons.Rounded.RocketLaunch
    GameShortcutId.AI_KEEP_ALIVE -> Icons.Rounded.Bolt
    GameShortcutId.REFRESH_RATE -> Icons.Rounded.Refresh
    GameShortcutId.BYPASS_CHARGING -> Icons.Rounded.BatteryChargingFull
    GameShortcutId.TOUCH_CONTROL -> Icons.Rounded.TouchApp
    GameShortcutId.WIFI_OPT -> Icons.Rounded.NetworkCheck
    GameShortcutId.DISABLE_GESTURES -> Icons.Rounded.Block
    GameShortcutId.BLOCK_QUICK -> Icons.Rounded.DoNotDisturb
    GameShortcutId.FLOATING_DISPLAY -> Icons.Rounded.Speed
    GameShortcutId.HANG_UP -> Icons.Rounded.Nightlight
    GameShortcutId.POPUP_BLOCK -> Icons.Rounded.NotificationsOff
    GameShortcutId.BLOCK_CALLS -> Icons.Rounded.CallEnd
    GameShortcutId.AIM_CROSSHAIR -> Icons.Rounded.GpsFixed
    GameShortcutId.SCOUT_FILTER -> Icons.Rounded.Visibility
    GameShortcutId.SORT_SETTINGS -> Icons.Rounded.GridView
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutSortSheet(
    currentOrder: List<GameShortcutId>,
    activeSet: Set<GameShortcutId>,
    onSaveOrder: (List<GameShortcutId>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var workingOrder by remember(currentOrder) { mutableStateOf(currentOrder) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 860.dp,
        containerColor = GlassSheetTint,
        scrimColor = Color.Black.copy(alpha = 0.56f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 4.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header mirroring Screenshot 2 ("X  Shortcut sort   Reset  Finish")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("shortcut_sort_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = InkPrimary)
                }
                Text(
                    text = "Shortcut sort",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        selectedIndex = null
                        workingOrder = GameShortcutId.defaultOrder
                    },
                    modifier = Modifier.testTag("shortcut_sort_reset")
                ) {
                    Text("Reset", color = InkSecondary, style = MaterialTheme.typography.labelLarge)
                }
                TextButton(
                    onClick = {
                        onSaveOrder(workingOrder)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("shortcut_sort_finish")
                ) {
                    Text("Finish", color = CyberCyan, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                Text(
                    text = if (selectedIndex == null) {
                        "Tap any tile, then tap another to swap order. Top 6 appear in Game Space."
                    } else {
                        "Selected #${selectedIndex!! + 1} (${workingOrder[selectedIndex!!].shortLabel}) — tap destination tile to swap."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selectedIndex != null) CyberCyan else InkSecondary
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                itemsIndexed(workingOrder, key = { _, id -> id.name }) { idx, shortcut ->
                    val isSelected = selectedIndex == idx
                    val isInTop6 = idx < 6
                    val isActive = shortcut in activeSet

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                when {
                                    isSelected -> CyberCyan.copy(alpha = 0.24f)
                                    isActive -> ElectricLime.copy(alpha = 0.14f)
                                    else -> Color.White.copy(alpha = 0.08f)
                                }
                            )
                            .border(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = when {
                                    isSelected -> CyberCyan
                                    isInTop6 -> ElectricLime.copy(alpha = 0.45f)
                                    else -> Color.White.copy(alpha = 0.18f)
                                },
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                val first = selectedIndex
                                if (first == null) {
                                    selectedIndex = idx
                                } else if (first == idx) {
                                    selectedIndex = null
                                } else {
                                    val copy = workingOrder.toMutableList()
                                    val tmp = copy[first]
                                    copy[first] = copy[idx]
                                    copy[idx] = tmp
                                    workingOrder = copy
                                    selectedIndex = null
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("sort_tile_${shortcut.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> CyberCyan
                                        isActive -> ElectricLime.copy(alpha = 0.25f)
                                        else -> Color.White.copy(alpha = 0.12f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = shortcutIcon(shortcut),
                                contentDescription = shortcut.label,
                                tint = when {
                                    isSelected -> Color(0xFF04140D)
                                    isActive -> ElectricLime
                                    isInTop6 -> InkPrimary
                                    else -> InkSecondary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = shortcut.label.replace("\n", " "),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = if (isSelected) CyberCyan else InkPrimary
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Text(
                text = "Top 6 highlighted slots sync directly to your floating Game Space drawer",
                style = MaterialTheme.typography.labelSmall,
                color = ThermalAmber,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
        }
    }
}
