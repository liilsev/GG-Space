package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.GameProfileEntity
import com.example.system.BoostProfile
import com.example.ui.coverArtLabel
import com.example.ui.formatPlaytime
import com.example.ui.formatRelativeTime
import com.example.ui.parseBoostProfile
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElevatedDeck
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.SlateDeck
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.ThermalAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GameProfileSheet(
    profile: GameProfileEntity,
    supportedRefreshRates: List<Int>,
    onSave: (GameProfileEntity) -> Unit,
    onLaunch: (GameProfileEntity) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember(profile.packageName) { mutableStateOf(profile.displayName) }
    var coverArtKey by remember(profile.packageName) { mutableStateOf(profile.coverArtKey) }
    var boostProfile by remember(profile.packageName) { mutableStateOf(parseBoostProfile(profile.boostProfile)) }
    var targetFps by remember(profile.packageName) { mutableIntStateOf(profile.targetFps) }
    var autoDnd by remember(profile.packageName) { mutableStateOf(profile.autoDnd) }
    var keepScreenOn by remember(profile.packageName) { mutableStateOf(profile.keepScreenOn) }
    var isPinned by remember(profile.packageName) { mutableStateOf(profile.isPinned) }
    var touchSens by remember(profile.packageName) { mutableFloatStateOf(profile.touchSensitivity) }
    var swipeResp by remember(profile.packageName) { mutableFloatStateOf(profile.swipeResponsiveness) }
    var edgeGuard by remember(profile.packageName) { mutableIntStateOf(profile.edgeGuardDp) }

    val fpsChoices = remember(supportedRefreshRates) {
        (listOf(30, 60, 90, 120) + supportedRefreshRates).distinct().sorted()
    }

    fun buildUpdated(): GameProfileEntity = profile.copy(
        displayName = displayName.trim().ifEmpty { profile.displayName },
        coverArtKey = coverArtKey,
        boostProfile = boostProfile.name,
        targetFps = targetFps,
        autoDnd = autoDnd,
        keepScreenOn = keepScreenOn,
        isPinned = isPinned,
        touchSensitivity = touchSens,
        swipeResponsiveness = swipeResp,
        edgeGuardDp = edgeGuard
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 820.dp,
        containerColor = com.example.ui.theme.GlassSheetTint,
        scrimColor = Color.Black.copy(alpha = 0.45f),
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
        modifier = Modifier.testTag("game_profile_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("GAME PROFILE TUNING", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                    Text(
                        "${formatPlaytime(profile.trackedPlaytimeMs)} played • ${profile.launchCount} launches • Last: ${formatRelativeTime(profile.lastLaunchedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberCyan
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("profile_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close profile tuning", tint = InkPrimary)
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricLime,
                    unfocusedBorderColor = TacticalBorder,
                    focusedContainerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f),
                    unfocusedContainerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f)
                )
            )

            // Cover art style picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("CARD COVER ART", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("app_icon", "sci_fi", "tactical", "fantasy").forEach { key ->
                        FilterChip(
                            selected = coverArtKey == key,
                            onClick = { coverArtKey = key },
                            label = { Text(coverArtLabel(key), style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberCyan.copy(alpha = 0.2f),
                                selectedLabelColor = CyberCyan,
                                containerColor = ElevatedDeck
                            )
                        )
                    }
                }
            }

            // Performance profile
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("PERFORMANCE PROFILE", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoostProfile.entries.forEach { mode ->
                        val c = when (mode) {
                            BoostProfile.ECO -> CyberCyan
                            BoostProfile.BALANCED -> ElectricLime
                            BoostProfile.TURBO -> ShieldCrimson
                        }
                        FilterChip(
                            selected = boostProfile == mode,
                            onClick = { boostProfile = mode },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c.copy(alpha = 0.22f),
                                selectedLabelColor = c,
                                containerColor = ElevatedDeck
                            )
                        )
                    }
                }
            }

            // Target FPS chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("TARGET FPS", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fpsChoices.forEach { fps ->
                        FilterChip(
                            selected = targetFps == fps,
                            onClick = { targetFps = fps },
                            label = { Text("$fps FPS", style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricLime.copy(alpha = 0.2f),
                                selectedLabelColor = ElectricLime,
                                containerColor = ElevatedDeck
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = TacticalBorder)

            // Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.DoNotDisturbOn, contentDescription = null, tint = ShieldCrimson)
                    Text("Auto Do Not Disturb on launch", style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                }
                Switch(
                    checked = autoDnd,
                    onCheckedChange = { autoDnd = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = InkPrimary, checkedTrackColor = ShieldCrimson)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = ThermalAmber)
                    Text("Keep screen awake", style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                }
                Switch(
                    checked = keepScreenOn,
                    onCheckedChange = { keepScreenOn = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = InkOnAccent, checkedTrackColor = ThermalAmber)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pin to top of Arena grid", style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                Switch(
                    checked = isPinned,
                    onCheckedChange = { isPinned = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = InkOnAccent, checkedTrackColor = ElectricLime)
                )
            }

            HorizontalDivider(color = TacticalBorder)

            // Per-game Touch Sensitivity tuning
            Text("PER-GAME TOUCH SENSITIVITY", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            ProfileSlider("Sensitivity", "${String.format("%.2f", touchSens)}x", touchSens, 0.5f..2.5f, CyberCyan) { touchSens = it }
            ProfileSlider("Swipe Response", "${String.format("%.2f", swipeResp)}x", swipeResp, 0.5f..2.5f, ElectricLime) { swipeResp = it }
            ProfileSlider("Edge Guard", "$edgeGuard dp", edgeGuard.toFloat(), 0f..40f, ThermalAmber) { edgeGuard = it.roundToInt() }

            // Action Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onSave(buildUpdated()) },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("profile_save_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = InkOnAccent)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = {
                        val updated = buildUpdated()
                        onSave(updated)
                        onLaunch(updated)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("profile_launch_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = InkOnAccent)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Launch", style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = { onRemove(profile.packageName) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_remove_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ShieldCrimson.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = ShieldCrimson, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Remove from Arena", style = MaterialTheme.typography.labelLarge, color = ShieldCrimson)
            }
        }
    }
}

@Composable
private fun ProfileSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: androidx.compose.ui.graphics.Color,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = color)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = TacticalBorder
            )
        )
    }
}
