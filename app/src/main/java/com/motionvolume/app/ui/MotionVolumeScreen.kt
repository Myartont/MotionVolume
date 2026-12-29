package com.motionvolume.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HeaderRow(
            headphoneStatus = activeHeadphones,
            isRunning = state.isRunning
        )

        LiveStatusCard(
            state = state,
            settings = settings,
            headphoneStatus = activeHeadphones,
            onToggleService = onToggleService
        )

        PresetCard(
            settings = settings,
            onSelectPreset = onSelectPreset
        )

        VolumeRangeCard(
            settings = settings,
            onVolumeRangeChange = onVolumeRangeChange
        )

        MotionTuningCard(
            settings = settings,
            onSensitivityChange = onSensitivityChange,
            onResponsivenessChange = onResponsivenessChange
        )

        BluetoothAutoStartCard(
            settings = settings,
            hasBluetoothPermission = hasBluetoothPermission,
            isBatteryUnrestricted = isBatteryUnrestricted,
            pairedDevices = pairedDevices,
            onAutoStartChange = onAutoStartBluetoothChange,
            onAutoStopChange = onAutoStopBluetoothChange,
            onAnyAudioChange = onAutoStartAnyAudioChange,
            onToggleDevice = onToggleAutoStartDevice,
            onRequestPermission = onRequestBluetoothPermission,
            onRefreshDevices = onRefreshPairedDevices,
            onOpenBatterySettings = onOpenBatterySettings
        )

        BehaviorOptionsCard(
            settings = settings,
            onHeadphonesOnlyChange = onHeadphonesOnlyChange,
            onKeepAwakeChange = onKeepAwakeChange
        )

        Text(
            text = "Tip: Add the \"Motion Vol\" Quick Settings tile to toggle on/off from your notification shade.",
            color = AppColors.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun HeaderRow(
    headphoneStatus: HeadphoneStatus,
    isRunning: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "MotionVolume",
                color = AppColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
            Text(
                text = if (isRunning) "Auto-adjusting with motion" else "Ready for your shift",
                color = AppColors.TextSecondary,
                fontSize = 13.sp
            )
        }

        val badgeBg = if (headphoneStatus.connected) AppColors.EmeraldDark else AppColors.SurfaceElevated
        val badgeDot = if (headphoneStatus.connected) AppColors.Emerald else AppColors.TextSecondary
        val badgeText = if (headphoneStatus.connected) {
            headphoneStatus.deviceTypeLabel.ifEmpty { "Headphones" }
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
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(badgeDot)
                )
                Text(
                    text = badgeText,
                    color = AppColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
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
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (state.isRunning) phaseColor.copy(alpha = 0.45f) else AppColors.Border
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        val displayVol = if (state.isRunning) {
                            state.currentVolumePercent
                        } else {
                            settings.safeMinPercent
                        }
                        Text(
                            text = "$displayVol%",
                            color = AppColors.TextPrimary,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isRunning) {
                                "step ${state.currentVolumeIndex}/${state.maxVolumeIndex}"
                            } else {
                                "range ${settings.safeMinPercent}%–${settings.safeMaxPercent}%"
                            },
                            color = AppColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 7.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "MOTION",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f", state.rmsAccelMs2),
                        color = AppColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "m/s² RMS",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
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
                        text = "Stopped (${settings.safeMinPercent}%)",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = headphoneStatus.deviceName,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Text(
                        text = "Full Motion (${settings.safeMaxPercent}%)",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Button(
                onClick = onToggleService,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isRunning) AppColors.SurfaceElevated else AppColors.Amber,
                    contentColor = if (state.isRunning) AppColors.Rose else Color(0xFF1A1100)
                ),
                border = if (state.isRunning) BorderStroke(1.dp, AppColors.Rose.copy(alpha = 0.55f)) else null
            ) {
                Text(
                    text = if (state.isRunning) "STOP MOTION VOLUME" else "START MOTION VOLUME",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

@Composable
private fun PresetCard(
    settings: AppSettings,
    onSelectPreset: (MotionPreset) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Quick Presets",
                color = AppColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )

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
                            Text(
                                text = preset.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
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
                            selected = selected,
                            borderColor = AppColors.Border,
                            selectedBorderColor = AppColors.Amber
                        )
                    )
                }
            }

            val activePreset = MotionPreset.entries.firstOrNull {
                abs(settings.sensitivity - it.sensitivity) < 0.02f &&
                    abs(settings.responsiveness - it.responsiveness) < 0.02f
            }
            Text(
                text = activePreset?.description ?: "Custom tuning active",
                color = AppColors.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun VolumeRangeCard(
    settings: AppSettings,
    onVolumeRangeChange: (Int, Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Headphone Volume Range",
                    color = AppColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${settings.safeMinPercent}% → ${settings.safeMaxPercent}%",
                    color = AppColors.Amber,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            RangeSlider(
                value = settings.safeMinPercent.toFloat()..settings.safeMaxPercent.toFloat(),
                onValueChange = { range ->
                    val minV = (range.start / 5f).roundToInt() * 5
                    val maxV = (range.endInclusive / 5f).roundToInt() * 5
                    onVolumeRangeChange(minV.coerceIn(0, 95), maxV.coerceIn(minV.coerceIn(0, 95), 100))
                },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = AppColors.Amber,
                    activeTrackColor = AppColors.Amber,
                    inactiveTrackColor = AppColors.SurfaceElevated
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "When Stopped",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "${settings.safeMinPercent}%",
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "When Moving",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "${settings.safeMaxPercent}%",
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MotionTuningCard(
    settings: AppSettings,
    onSensitivityChange: (Float) -> Unit,
    onResponsivenessChange: (Float) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Motion Sensitivity",
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${(settings.sensitivity * 100).roundToInt()}%",
                        color = AppColors.Sky,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(
                    text = "Higher reaches max volume on smoother floors or cushioned pockets.",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
                Slider(
                    value = settings.sensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.05f..1.0f,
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
                    Text("Bumpy / Mounted", color = AppColors.TextSecondary, fontSize = 11.sp)
                    Text("Smooth / Pocket", color = AppColors.TextSecondary, fontSize = 11.sp)
                }
            }

            HorizontalDivider(color = AppColors.Border)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Drop-off Speed",
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            settings.responsiveness >= 0.72f -> "Snappy"
                            settings.responsiveness <= 0.35f -> "Smooth"
                            else -> "Balanced"
                        },
                        color = AppColors.Sky,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Controls how quickly volume drops when slowing or stopping.",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
                Slider(
                    value = settings.responsiveness,
                    onValueChange = onResponsivenessChange,
                    valueRange = 0.05f..1.0f,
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
                    Text("Steady Hold", color = AppColors.TextSecondary, fontSize = 11.sp)
                    Text("Instant Drop", color = AppColors.TextSecondary, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun BluetoothAutoStartCard(
    settings: AppSettings,
    hasBluetoothPermission: Boolean,
    isBatteryUnrestricted: Boolean,
    pairedDevices: List<PairedBluetoothDevice>,
    onAutoStartChange: (Boolean) -> Unit,
    onAutoStopChange: (Boolean) -> Unit,
    onAnyAudioChange: (Boolean) -> Unit,
    onToggleDevice: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onRefreshDevices: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(
            1.dp,
            if (settings.autoStartOnBluetooth) AppColors.Sky.copy(alpha = 0.45f) else AppColors.Border
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ToggleRow(
                title = "Auto-Start on Bluetooth",
                subtitle = "Automatically launch when your warehouse headphones connect.",
                checked = settings.autoStartOnBluetooth,
                onCheckedChange = onAutoStartChange
            )

            AnimatedVisibility(visible = settings.autoStartOnBluetooth) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = AppColors.Border)

                    ToggleRow(
                        title = "Auto-Stop on Disconnect",
                        subtitle = "Stop the service automatically when headphones disconnect.",
                        checked = settings.autoStopOnBluetoothDisconnect,
                        onCheckedChange = onAutoStopChange
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.autoStartAnyAudioDevice,
                            onClick = { onAnyAudioChange(true) },
                            label = {
                                Text(
                                    text = "Any BT Headphones",
                                    fontSize = 12.sp,
                                    fontWeight = if (settings.autoStartAnyAudioDevice) FontWeight.Bold else FontWeight.Medium
                                )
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
                                selected = settings.autoStartAnyAudioDevice,
                                borderColor = AppColors.Border,
                                selectedBorderColor = AppColors.Amber
                            )
                        )

                        FilterChip(
                            selected = !settings.autoStartAnyAudioDevice,
                            onClick = { onAnyAudioChange(false) },
                            label = {
                                val count = settings.autoStartDeviceAddresses.size
                                Text(
                                    text = if (count > 0) "Specific ($count)" else "Specific Devices",
                                    fontSize = 12.sp,
                                    fontWeight = if (!settings.autoStartAnyAudioDevice) FontWeight.Bold else FontWeight.Medium
                                )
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
                        Surface(
                            color = AppColors.SurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AppColors.Border)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Grant Nearby Devices permission to identify your paired headphones.",
                                    color = AppColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                                OutlinedButton(
                                    onClick = onRequestPermission,
                                    border = BorderStroke(1.dp, AppColors.Sky),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Allow Bluetooth Access",
                                        color = AppColors.Sky,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    } else if (!settings.autoStartAnyAudioDevice) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Select Paired Headphones",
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
                                    text = "No paired Bluetooth devices found. Pair your headphones in Android Settings, then tap Refresh.",
                                    color = AppColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            } else {
                                Surface(
                                    color = AppColors.SurfaceElevated,
                                    shape = RoundedCornerShape(12.dp),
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
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (device.isAudioDevice) {
                                                            "Audio • ${device.address}"
                                                        } else {
                                                            device.address
                                                        },
                                                        color = AppColors.TextSecondary,
                                                        fontSize = 11.sp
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
                    }

                    if (!isBatteryUnrestricted) {
                        Surface(
                            color = AppColors.AmberDark.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AppColors.Amber.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = "Background Auto-Start Tip",
                                        color = AppColors.Amber,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Set MotionVolume battery to Unrestricted so Android allows silent auto-launch.",
                                        color = AppColors.TextPrimary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenBatterySettings,
                                    border = BorderStroke(1.dp, AppColors.Amber),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Settings", color = AppColors.Amber, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BehaviorOptionsCard(
    settings: AppSettings,
    onHeadphonesOnlyChange: (Boolean) -> Unit,
    onKeepAwakeChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ToggleRow(
                title = "Headphones Only",
                subtitle = "Only adjust volume when Bluetooth, wired, or USB headphones are connected.",
                checked = settings.headphonesOnly,
                onCheckedChange = onHeadphonesOnlyChange
            )

            HorizontalDivider(color = AppColors.Border)

            ToggleRow(
                title = "Keep Active in Pocket",
                subtitle = "Prevents Android sleep from pausing the accelerometer while screen is off.",
                checked = settings.keepAwakeInPocket,
                onCheckedChange = onKeepAwakeChange
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = AppColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF1A1100),
                checkedTrackColor = AppColors.Amber,
                uncheckedThumbColor = AppColors.TextSecondary,
                uncheckedTrackColor = AppColors.SurfaceElevated
            )
        )
    }
}
