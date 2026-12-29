package com.motionvolume.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motionvolume.app.model.AppSettings
import com.motionvolume.app.model.HeadphoneStatus
import com.motionvolume.app.model.MotionPhase
import com.motionvolume.app.model.MotionPreset
import com.motionvolume.app.model.PairedBluetoothDevice
import com.motionvolume.app.model.ServiceState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotionVolumeScreen(
    settings: AppSettings,
    state: ServiceState,
    liveHeadphones: HeadphoneStatus,
    hasBluetoothPermission: Boolean,
    isBatteryUnrestricted: Boolean,
    pairedDevices: List<PairedBluetoothDevice>,
    onToggleService: () -> Unit,
    onVolumeRangeChange: (minPct: Int, maxPct: Int) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onResponsivenessChange: (Float) -> Unit,
    onSelectPreset: (MotionPreset) -> Unit,
    onHeadphonesOnlyChange: (Boolean) -> Unit,
    onKeepAwakeChange: (Boolean) -> Unit,
    onAutoStartBluetoothChange: (Boolean) -> Unit,
    onAutoStopBluetoothChange: (Boolean) -> Unit,
    onAutoStartAnyAudioChange: (Boolean) -> Unit,
    onToggleAutoStartDevice: (String) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRefreshPairedDevices: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val activeHeadphones = if (state.isRunning) state.headphoneStatus else liveHeadphones
    var showBluetoothDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HeaderRow(headphoneStatus = activeHeadphones)

        LiveStatusCard(
            state = state,
            settings = settings,
            headphoneStatus = activeHeadphones,
            onToggleService = onToggleService
        )

        PresetRow(
            settings = settings,
            onSelectPreset = onSelectPreset
        )

        UnifiedTuningCard(
            settings = settings,
            onVolumeRangeChange = onVolumeRangeChange,
            onSensitivityChange = onSensitivityChange,
            onResponsivenessChange = onResponsivenessChange,
            modifier = Modifier.weight(1f, fill = false)
        )

        CompactOptionsCard(
            settings = settings,
            isBatteryUnrestricted = isBatteryUnrestricted,
            onAutoStartChange = onAutoStartBluetoothChange,
            onConfigureBluetooth = {
                onRefreshPairedDevices()
                showBluetoothDialog = true
            },
            onHeadphonesOnlyChange = onHeadphonesOnlyChange,
            onKeepAwakeChange = onKeepAwakeChange
        )
    }

    if (showBluetoothDialog) {
        BluetoothAutoStartDialog(
            settings = settings,
            hasBluetoothPermission = hasBluetoothPermission,
            isBatteryUnrestricted = isBatteryUnrestricted,
            pairedDevices = pairedDevices,
            onAutoStopChange = onAutoStopBluetoothChange,
            onAnyAudioChange = onAutoStartAnyAudioChange,
            onToggleDevice = onToggleAutoStartDevice,
            onRequestPermission = onRequestBluetoothPermission,
            onRefreshDevices = onRefreshPairedDevices,
            onOpenBatterySettings = onOpenBatterySettings,
            onDismiss = { showBluetoothDialog = false }
        )
    }
}

@Composable
private fun HeaderRow(headphoneStatus: HeadphoneStatus) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "MotionVolume",
            color = AppColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp
        )

        val badgeBg = if (headphoneStatus.connected) AppColors.EmeraldDark else AppColors.SurfaceElevated
        val badgeDot = if (headphoneStatus.connected) AppColors.Emerald else AppColors.TextSecondary
        val badgeText = if (headphoneStatus.connected) {
            headphoneStatus.deviceName.take(20)
        } else {
            "No Headphones"
        }

        Surface(
            color = badgeBg,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(
                1.dp,
                if (headphoneStatus.connected) AppColors.Emerald.copy(alpha = 0.45f) else AppColors.Border
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(badgeDot)
                )
                Text(
                    text = badgeText,
                    color = AppColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiveStatusCard(
    state: ServiceState,
    settings: AppSettings,
    headphoneStatus: HeadphoneStatus,
    onToggleService: () -> Unit
) {
    val animatedMotion by animateFloatAsState(
        targetValue = state.motionLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "motionLevel"
    )

    val phaseColor by animateColorAsState(
        targetValue = when {
            !state.isRunning -> AppColors.TextSecondary
            state.isPaused -> AppColors.Amber
            state.phase == MotionPhase.WAITING_FOR_HEADPHONES -> AppColors.Amber
            state.phase == MotionPhase.MOVING -> AppColors.Emerald
            state.phase == MotionPhase.SLOWING -> AppColors.Sky
            else -> AppColors.Sky
        },
        label = "phaseColor"
    )

    val phaseLabel = when {
        !state.isRunning -> "OFF"
        state.isPaused -> "PAUSED"
        state.phase == MotionPhase.WAITING_FOR_HEADPHONES -> "WAITING FOR HEADPHONES"
        state.phase == MotionPhase.MOVING -> "MOVING • BOOSTING"
        state.phase == MotionPhase.SLOWING -> "SLOWING DOWN"
        else -> "STOPPED • IDLE"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (state.isRunning) phaseColor.copy(alpha = 0.45f) else AppColors.Border
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = phaseLabel,
                        color = phaseColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        val displayVol = if (state.isRunning) {
                            state.currentVolumePercent
                        } else {
                            settings.safeMinPercent
                        }
                        Text(
                            text = "$displayVol%",
                            color = AppColors.TextPrimary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isRunning) {
                                "step ${state.currentVolumeIndex}/${state.maxVolumeIndex}"
                            } else {
                                "${settings.safeMinPercent}%–${settings.safeMaxPercent}%"
                            },
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "MOTION",
                        color = AppColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = String.format(Locale.US, "%.2f", state.rmsAccelMs2),
                            color = AppColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "m/s²",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(AppColors.SurfaceElevated)
                ) {
                    if (animatedMotion > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedMotion)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(AppColors.Sky, AppColors.Amber, AppColors.Emerald)
                                    )
                                )
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Stopped ${settings.safeMinPercent}%",
                        color = AppColors.TextSecondary,
                        fontSize = 10.sp
                    )
                    Text(
                        text = if (headphoneStatus.connected) headphoneStatus.deviceTypeLabel else "Idle",
                        color = AppColors.TextSecondary,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "Moving ${settings.safeMaxPercent}%",
                        color = AppColors.TextSecondary,
                        fontSize = 10.sp
                    )
                }
            }

            Button(
                onClick = onToggleService,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isRunning) AppColors.SurfaceElevated else AppColors.Amber,
                    contentColor = if (state.isRunning) AppColors.Rose else Color(0xFF1A1100)
                ),
                border = if (state.isRunning) BorderStroke(1.dp, AppColors.Rose.copy(alpha = 0.55f)) else null
            ) {
                Text(
                    text = if (state.isRunning) "STOP MOTION VOLUME" else "START MOTION VOLUME",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PresetRow(
    settings: AppSettings,
    onSelectPreset: (MotionPreset) -> Unit
) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 34.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MotionPreset.entries.forEach { preset ->
                val selected =
                    abs(settings.sensitivity - preset.sensitivity) < 0.02f &&
                        abs(settings.responsiveness - preset.responsiveness) < 0.02f
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset) },
                    label = {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text = preset.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = AppColors.Surface,
                        labelColor = AppColors.TextSecondary,
                        selectedContainerColor = AppColors.AmberDark,
                        selectedLabelColor = AppColors.Amber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = AppColors.Border,
                        selectedBorderColor = AppColors.Amber
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedTuningCard(
    settings: AppSettings,
    onVolumeRangeChange: (Int, Int) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onResponsivenessChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 30.dp) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 1. Volume Range
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Volume Range",
                        color = AppColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Stopped ${settings.safeMinPercent}% → Moving ${settings.safeMaxPercent}%",
                        color = AppColors.Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                RangeSlider(
                    value = settings.safeMinPercent.toFloat()..settings.safeMaxPercent.toFloat(),
                    onValueChange = { range ->
                        val minV = (range.start / 5f).roundToInt() * 5
                        val maxV = (range.endInclusive / 5f).roundToInt() * 5
                        onVolumeRangeChange(
                            minV.coerceIn(0, 95),
                            maxV.coerceIn(minV.coerceIn(0, 95), 100)
                        )
                    },
                    valueRange = 0f..100f,
                    modifier = Modifier.height(30.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = AppColors.Amber,
                        activeTrackColor = AppColors.Amber,
                        inactiveTrackColor = AppColors.SurfaceElevated
                    )
                )

                HorizontalDivider(color = AppColors.Border.copy(alpha = 0.7f))

                // 2. Motion Sensitivity
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Motion Sensitivity",
                        color = AppColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${(settings.sensitivity * 100).roundToInt()}%",
                        color = AppColors.Sky,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Slider(
                    value = settings.sensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.05f..1.0f,
                    modifier = Modifier.height(30.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = AppColors.Sky,
                        activeTrackColor = AppColors.Sky,
                        inactiveTrackColor = AppColors.SurfaceElevated
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Bumpy / Mounted", color = AppColors.TextSecondary, fontSize = 10.sp)
                    Text("Smooth / Pocket", color = AppColors.TextSecondary, fontSize = 10.sp)
                }

                HorizontalDivider(color = AppColors.Border.copy(alpha = 0.7f))

                // 3. Drop-off Speed
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Drop-off Speed",
                        color = AppColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            settings.responsiveness >= 0.72f -> "Snappy"
                            settings.responsiveness <= 0.35f -> "Smooth"
                            else -> "Balanced"
                        },
                        color = AppColors.Sky,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = settings.responsiveness,
                    onValueChange = onResponsivenessChange,
                    valueRange = 0.05f..1.0f,
                    modifier = Modifier.height(30.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = AppColors.Sky,
                        activeTrackColor = AppColors.Sky,
                        inactiveTrackColor = AppColors.SurfaceElevated
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Steady Hold", color = AppColors.TextSecondary, fontSize = 10.sp)
                    Text("Instant Drop", color = AppColors.TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun CompactOptionsCard(
    settings: AppSettings,
    isBatteryUnrestricted: Boolean,
    onAutoStartChange: (Boolean) -> Unit,
    onConfigureBluetooth: () -> Unit,
    onHeadphonesOnlyChange: (Boolean) -> Unit,
    onKeepAwakeChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Bluetooth Auto-Start + Configure button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BT Auto-Start",
                        color = AppColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val summary = when {
                        !settings.autoStartOnBluetooth -> "Off"
                        settings.autoStartAnyAudioDevice -> "Any BT headphones"
                        settings.autoStartDeviceAddresses.isEmpty() -> "Pick headphones"
                        else -> "${settings.autoStartDeviceAddresses.size} device(s) selected"
                    }
                    Text(
                        text = if (settings.autoStartOnBluetooth && !isBatteryUnrestricted) {
                            "$summary • Battery tip"
                        } else {
                            summary
                        },
                        color = if (settings.autoStartOnBluetooth && !isBatteryUnrestricted) {
                            AppColors.Amber
                        } else {
                            AppColors.TextSecondary
                        },
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = AppColors.SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (settings.autoStartOnBluetooth) AppColors.Sky.copy(alpha = 0.6f) else AppColors.Border
                    ),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onConfigureBluetooth)
                ) {
                    Text(
                        text = "Devices",
                        color = AppColors.Sky,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Switch(
                    checked = settings.autoStartOnBluetooth,
                    onCheckedChange = onAutoStartChange,
                    modifier = Modifier.scale(0.82f),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF1A1100),
                        checkedTrackColor = AppColors.Amber,
                        uncheckedThumbColor = AppColors.TextSecondary,
                        uncheckedTrackColor = AppColors.SurfaceElevated
                    )
                )
            }

            HorizontalDivider(color = AppColors.Border.copy(alpha = 0.7f))

            // Row 2: Two side-by-side compact toggle tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactTogglePill(
                    label = "Headphones Only",
                    checked = settings.headphonesOnly,
                    onToggle = { onHeadphonesOnlyChange(!settings.headphonesOnly) },
                    modifier = Modifier.weight(1f)
                )
                CompactTogglePill(
                    label = "Pocket Wake",
                    checked = settings.keepAwakeInPocket,
                    onToggle = { onKeepAwakeChange(!settings.keepAwakeInPocket) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CompactTogglePill(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle),
        color = if (checked) AppColors.AmberDark.copy(alpha = 0.65f) else AppColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (checked) AppColors.Amber.copy(alpha = 0.65f) else AppColors.Border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = if (checked) AppColors.TextPrimary else AppColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (checked) AppColors.Amber else AppColors.Border)
            )
        }
    }
}

@Composable
private fun BluetoothAutoStartDialog(
    settings: AppSettings,
    hasBluetoothPermission: Boolean,
    isBatteryUnrestricted: Boolean,
    pairedDevices: List<PairedBluetoothDevice>,
    onAutoStopChange: (Boolean) -> Unit,
    onAnyAudioChange: (Boolean) -> Unit,
    onToggleDevice: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onRefreshDevices: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        titleContentColor = AppColors.TextPrimary,
        textContentColor = AppColors.TextSecondary,
        title = {
            Text(
                text = "Bluetooth Auto-Start",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Auto-Stop on Disconnect",
                            color = AppColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Stop automatically when headset disconnects",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = settings.autoStopOnBluetoothDisconnect,
                        onCheckedChange = onAutoStopChange,
                        modifier = Modifier.scale(0.82f),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF1A1100),
                            checkedTrackColor = AppColors.Amber,
                            uncheckedThumbColor = AppColors.TextSecondary,
                            uncheckedTrackColor = AppColors.SurfaceElevated
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.autoStartAnyAudioDevice,
                        onClick = { onAnyAudioChange(true) },
                        label = { Text("Any BT", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = AppColors.SurfaceElevated,
                            labelColor = AppColors.TextSecondary,
                            selectedContainerColor = AppColors.AmberDark,
                            selectedLabelColor = AppColors.Amber
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = settings.autoStartAnyAudioDevice,
                            borderColor = AppColors.Border,
                            selectedBorderColor = AppColors.Amber
                        )
                    )
                    FilterChip(
                        selected = !settings.autoStartAnyAudioDevice,
                        onClick = { onAnyAudioChange(false) },
                        label = {
                            val n = settings.autoStartDeviceAddresses.size
                            Text(if (n > 0) "Specific ($n)" else "Specific", fontSize = 12.sp)
                        },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = AppColors.SurfaceElevated,
                            labelColor = AppColors.TextSecondary,
                            selectedContainerColor = AppColors.AmberDark,
                            selectedLabelColor = AppColors.Amber
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = !settings.autoStartAnyAudioDevice,
                            borderColor = AppColors.Border,
                            selectedBorderColor = AppColors.Amber
                        )
                    )
                }

                if (!hasBluetoothPermission) {
                    OutlinedButton(
                        onClick = onRequestPermission,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, AppColors.Sky),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Allow Bluetooth Access", color = AppColors.Sky)
                    }
                } else if (!settings.autoStartAnyAudioDevice) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Paired Devices",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = onRefreshDevices) {
                            Text("Refresh", color = AppColors.Sky, fontSize = 12.sp)
                        }
                    }

                    if (pairedDevices.isEmpty()) {
                        Text(
                            text = "No paired Bluetooth devices found.",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        Surface(
                            color = AppColors.SurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AppColors.Border)
                        ) {
                            Column {
                                pairedDevices.forEachIndexed { idx, device ->
                                    val checked = settings.autoStartDeviceAddresses.any {
                                        it.equals(device.address, ignoreCase = true)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleDevice(device.address) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { onToggleDevice(device.address) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = AppColors.Amber,
                                                checkmarkColor = Color(0xFF1A1100),
                                                uncheckedColor = AppColors.TextSecondary
                                            )
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = device.name,
                                                color = AppColors.TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (device.isAudioDevice) "Audio • ${device.address}" else device.address,
                                                color = AppColors.TextSecondary,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                    if (idx < pairedDevices.lastIndex) {
                                        HorizontalDivider(color = AppColors.Border)
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isBatteryUnrestricted) {
                    Surface(
                        color = AppColors.AmberDark.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AppColors.Amber.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "For silent background auto-launch on Android 12+, set MotionVolume battery usage to Unrestricted.",
                                color = AppColors.TextPrimary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                            OutlinedButton(
                                onClick = onOpenBatterySettings,
                                border = BorderStroke(1.dp, AppColors.Amber),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open Battery Settings", color = AppColors.Amber, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = AppColors.Amber, fontWeight = FontWeight.Bold)
            }
        }
    )
}
