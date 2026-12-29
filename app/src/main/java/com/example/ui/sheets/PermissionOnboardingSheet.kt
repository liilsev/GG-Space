package com.example.ui.sheets

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.system.GameShortcutActions
import com.example.system.SystemTelemetry
import com.example.ui.components.GlassContainer
import com.example.ui.components.glassBorderBrush
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.GlassNavTint
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ThermalAmber

private data class PermissionEntry(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color,
    val isGranted: Boolean,
    val testTag: String,
    val onGrant: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionOnboardingSheet(
    telemetry: SystemTelemetry,
    onOpenOverlaySettings: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenBarrageSettings: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onRefreshStatus: () -> Unit,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun readNotifGranted(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    var notifGranted by remember { mutableStateOf(readNotifGranted()) }
    var writeSettingsGranted by remember { mutableStateOf(GameShortcutActions.canWriteSystemSettings(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted || readNotifGranted()
        onRefreshStatus()
    }

    // Re-check all special & runtime permissions every time user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifGranted = readNotifGranted()
                writeSettingsGranted = GameShortcutActions.canWriteSystemSettings(context)
                onRefreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissions = listOf(
        PermissionEntry(
            id = "notifications",
            title = "Notifications",
            description = "Keeps the gaming sidebar ready and shows status alerts",
            icon = Icons.Rounded.NotificationsActive,
            accent = CyberCyan,
            isGranted = notifGranted,
            testTag = "perm_row_notifications",
            onGrant = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        ),
        PermissionEntry(
            id = "overlay",
            title = "Display Over Other Apps",
            description = "Shows the frosted edge sidebar, Game Block, Crosshair & Barrage",
            icon = Icons.Rounded.Layers,
            accent = ElectricLime,
            isGranted = telemetry.overlayPermissionGranted,
            testTag = "perm_row_overlay",
            onGrant = onOpenOverlaySettings
        ),
        PermissionEntry(
            id = "usage",
            title = "Usage Access",
            description = "Detects when a Game Launcher app opens so the sidebar auto-shows",
            icon = Icons.Rounded.QueryStats,
            accent = CyberCyan,
            isGranted = telemetry.usageAccessGranted,
            testTag = "perm_row_usage",
            onGrant = onOpenUsageSettings
        ),
        PermissionEntry(
            id = "dnd",
            title = "Do Not Disturb Access",
            description = "Blocks calls and alerts automatically during matches",
            icon = Icons.Rounded.DoNotDisturbOn,
            accent = ThermalAmber,
            isGranted = telemetry.dndGranted,
            testTag = "perm_row_dnd",
            onGrant = onOpenDndSettings
        ),
        PermissionEntry(
            id = "barrage",
            title = "Barrage Notification Access",
            description = "Streams incoming chats as transparent scrolling pills over games",
            icon = Icons.Rounded.Subtitles,
            accent = CyberCyan,
            isGranted = telemetry.barragePermissionGranted,
            testTag = "perm_row_barrage",
            onGrant = onOpenBarrageSettings
        ),
        PermissionEntry(
            id = "write_settings",
            title = "Modify System Settings",
            description = "Enables live brightness slider and auto-rotate lock in the edge drawer",
            icon = Icons.Rounded.Brightness6,
            accent = ThermalAmber,
            isGranted = writeSettingsGranted,
            testTag = "perm_row_write_settings",
            onGrant = onOpenWriteSettings
        )
    )

    val grantedCount = permissions.count { it.isGranted }
    val totalCount = permissions.size
    val nextMissing = permissions.firstOrNull { !it.isGranted }
    val allGranted = nextMissing == null

    ModalBottomSheet(
        onDismissRequest = onComplete,
        sheetState = sheetState,
        sheetMaxWidth = 860.dp,
        containerColor = GlassNavTint.copy(alpha = 0.94f),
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
        }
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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricLime.copy(alpha = 0.18f))
                            .border(1.dp, glassBorderBrush(ElectricLime, 0.7f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = ElectricLime,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (allGranted) "All Permissions Ready" else "Enable Game Mode Permissions",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Text(
                            text = "$grantedCount of $totalCount granted • Needed for full edge overlay & game lock",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    IconButton(
                        onClick = onComplete,
                        modifier = Modifier.testTag("perm_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close permissions",
                            tint = InkPrimary
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { grantedCount.toFloat() / totalCount.toFloat() },
                    color = if (allGranted) ElectricLime else CyberCyan,
                    trackColor = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    permissions.forEach { item ->
                        PermissionRowCard(item = item)
                    }
                }

                if (allGranted) {
                    Button(
                        onClick = onComplete,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricLime,
                            contentColor = InkOnAccent
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("perm_complete_button")
                    ) {
                        Text("Start GG Space", fontWeight = FontWeight.Bold)
                    }
                } else if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onComplete,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("perm_skip_button")
                        ) {
                            Text("Skip for now", color = InkSecondary)
                        }
                        Button(
                            onClick = { nextMissing?.onGrant?.invoke() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricLime,
                                contentColor = InkOnAccent
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("perm_allow_next_button")
                        ) {
                            Text("Allow ${nextMissing?.title ?: "Next"}", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Button(
                        onClick = { nextMissing?.onGrant?.invoke() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricLime,
                            contentColor = InkOnAccent
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("perm_allow_next_button")
                    ) {
                        Text("Allow ${nextMissing?.title ?: "Next"}", fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = onComplete,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("perm_skip_button")
                    ) {
                        Text("Skip for now", color = InkSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(item: PermissionEntry) {
    GlassContainer(
        shape = RoundedCornerShape(16.dp),
        topAlpha = if (item.isGranted) 0.12f else 0.16f,
        bottomAlpha = 0.05f,
        tint = if (item.isGranted) ElectricLime else Color.White,
        accent = if (item.isGranted) ElectricLime else null,
        borderWidth = 1.dp,
        onClick = if (!item.isGranted) item.onGrant else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(item.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background((if (item.isGranted) ElectricLime else item.accent).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = if (item.isGranted) ElectricLime else item.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            if (item.isGranted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Granted",
                    tint = ElectricLime,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(item.accent.copy(alpha = 0.2f))
                        .border(1.dp, item.accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ALLOW",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = item.accent
                    )
                }
            }
        }
    }
}
