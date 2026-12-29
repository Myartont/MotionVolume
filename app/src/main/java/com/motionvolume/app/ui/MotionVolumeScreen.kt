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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.material3.Icon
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
    onAudioBoostChange: (Boolean) -> Unit,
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
    var showInfoDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HeaderRow(
            headphoneStatus = activeHeadphones,
            onOpenInfo = { showInfoDialog = true }
        )

        LiveStatusCard(
            state = state,
            settings = settings,
            headphoneStatus = activeHeadphones,
            onToggleService = onToggleService
        )

        SegmentedPresetBar(
            settings = settings,
            onSelectPreset = onSelectPreset
        )

        UnifiedTuningCard(
            settings = settings,
            boostSupported = state.boostSupported,
            onVolumeRangeChange = onVolumeRangeChange,
            onAudioBoostChange = onAudioBoostChange,
            onSensitivityChange = onSensitivityChange,
            onResponsivenessChange = onResponsivenessChange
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

    if (showInfoDialog) {
        AppGuideDialog(onDismiss = { showInfoDialog = false })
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
private fun HeaderRow(
    headphoneStatus: HeadphoneStatus,
    onOpenInfo: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "MotionVolume",
            color = AppColors.TextPrimary,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val badgeBg = if (headphoneStatus.connected) AppColors.EmeraldDark else AppColors.Surface
            val badgeDot = if (headphoneStatus.connected) AppColors.Emerald else AppColors.TextSecondary
            val badgeText = if (headphoneStatus.connected) {
                headphoneStatus.deviceName.take(18)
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
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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

            Surface(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenInfo),
                color = AppColors.Surface,
                shape = CircleShape,
                border = BorderStroke(1.dp, AppColors.Border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "App Guide & Info",
                        tint = AppColors.Sky,
                        modifier = Modifier.size(18.dp)
                    )
                }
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
            color = if (state.isRunning) phaseColor.copy(alpha = 0.5f) else AppColors.Border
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(phaseColor)
                        )
                        Text(
                            text = phaseLabel,
                            color = phaseColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        val isBoosting = state.isRunning && state.currentBoostMb > 0
                        val displayVol = if (state.isRunning) {
                            state.effectiveVolumePercent
                        } else {
                            settings.safeMinPercent
                        }
                        Text(
                            text = "$displayVol%",
                            color = if (isBoosting) AppColors.Rose else AppColors.TextPrimary,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isBoosting -> String.format(
                                    Locale.US,
                                    "+%.1f dB boost",
                                    state.currentBoostMb / 100f
                                )
                                state.isRunning -> "step ${state.currentVolumeIndex}/${state.maxVolumeIndex}"
                                else -> "target ${settings.safeMinPercent}%–${settings.safeMaxPercent}%"
                            },
                            color = if (isBoosting) AppColors.Rose else AppColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isBoosting) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }

                // Live accelerometer telemetry pill
                Surface(
                    color = AppColors.SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AppColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "MOTION",
                            color = AppColors.TextSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = String.format(Locale.US, "%.2f", state.rmsAccelMs2),
                                color = AppColors.TextPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "m/s²",
                                color = AppColors.TextSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                }
            }

            // Live Motion Bar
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

@Composable
private fun SegmentedPresetBar(
    settings: AppSettings,
    onSelectPreset: (MotionPreset) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppColors.Surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MotionPreset.entries.forEach { preset ->
                val selected =
                    abs(settings.sensitivity - preset.sensitivity) < 0.02f &&
                        abs(settings.responsiveness - preset.responsiveness) < 0.02f
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (selected) AppColors.AmberDark else Color.Transparent
                        )
                        .clickable { onSelectPreset(preset) },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color.Transparent,
                        shape = RoundedCornerShape(9.dp),
                        border = if (selected) BorderStroke(1.dp, AppColors.Amber.copy(alpha = 0.7f)) else null
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = preset.label,
                                color = if (selected) AppColors.Amber else AppColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedTuningCard(
    settings: AppSettings,
    boostSupported: Boolean,
    onVolumeRangeChange: (Int, Int) -> Unit,
    onAudioBoostChange: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onResponsivenessChange: (Float) -> Unit
) {
    val boostActive = settings.audioBoostEnabled
    val isOver100 = boostActive && settings.safeMaxPercent > 100
    val sliderCeiling = if (boostActive) AppSettings.MAX_BOOST_PERCENT.toFloat() else 100f

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 28.dp) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Volume Range + Optional Audio Boost (>100%)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Volume Range",
                            color = AppColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onAudioBoostChange(!boostActive) },
                                color = if (boostActive) AppColors.Rose.copy(alpha = 0.2f) else AppColors.SurfaceElevated,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (boostActive) AppColors.Rose.copy(alpha = 0.75f) else AppColors.Border
                                )
                            ) {
                                Text(
                                    text = if (boostActive) "Boost ON" else "+Boost",
                                    color = if (boostActive) AppColors.Rose else AppColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }

                            Surface(
                                color = AppColors.SurfaceElevated,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${settings.safeMinPercent}% → ${settings.safeMaxPercent}%",
                                    color = if (isOver100) AppColors.Rose else AppColors.Amber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    RangeSlider(
                        value = settings.safeMinPercent.toFloat()..settings.safeMaxPercent.toFloat(),
                        onValueChange = { range ->
                            val minV = ((range.start / 5f).roundToInt() * 5).coerceIn(0, 100)
                            val maxCap = if (boostActive) AppSettings.MAX_BOOST_PERCENT else 100
                            val maxV = ((range.endInclusive / 5f).roundToInt() * 5).coerceIn(minV, maxCap)
                            onVolumeRangeChange(minV, maxV)
                        },
                        valueRange = 0f..sliderCeiling,
                        modifier = Modifier.height(28.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = if (isOver100) AppColors.Rose else AppColors.Amber,
                            activeTrackColor = if (isOver100) AppColors.Rose else AppColors.Amber,
                            inactiveTrackColor = AppColors.SurfaceElevated
                        )
                    )

                    val rightEndpoint = when {
                        boostActive && !boostSupported -> "Boost unsupported on device"
                        isOver100 -> String.format(
                            Locale.US,
                            "Moving %d%% (+%.1f dB)",
                            settings.safeMaxPercent,
                            (settings.safeMaxPercent - 100) / 10f
                        )
                        boostActive -> "Moving (${settings.safeMaxPercent}% / 200% max)"
                        else -> "Moving (${settings.safeMaxPercent}%)"
                    }
                    SliderEndpointsRow(
                        leftLabel = "Stopped (${settings.safeMinPercent}%)",
                        rightLabel = rightEndpoint
                    )
                }

                HorizontalDivider(color = AppColors.Border.copy(alpha = 0.7f))

                // 2. Motion Sensitivity
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SliderHeaderRow(
                        title = "Motion Sensitivity",
                        valueText = "${(settings.sensitivity * 100).roundToInt()}%",
                        accentColor = AppColors.Sky
                    )
                    Slider(
                        value = settings.sensitivity,
                        onValueChange = onSensitivityChange,
                        valueRange = 0.05f..1.0f,
                        modifier = Modifier.height(28.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = AppColors.Sky,
                            activeTrackColor = AppColors.Sky,
                            inactiveTrackColor = AppColors.SurfaceElevated
                        )
                    )
                    SliderEndpointsRow(
                        leftLabel = "Bumpy / Mounted",
                        rightLabel = "Smooth / Pocket"
                    )
                }

                HorizontalDivider(color = AppColors.Border.copy(alpha = 0.7f))

                // 3. Drop-off Speed
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SliderHeaderRow(
                        title = "Drop-off Speed",
                        valueText = when {
                            settings.responsiveness >= 0.72f -> "Snappy"
                            settings.responsiveness <= 0.35f -> "Smooth"
                            else -> "Balanced"
                        },
                        accentColor = AppColors.Sky
                    )
                    Slider(
                        value = settings.responsiveness,
                        onValueChange = onResponsivenessChange,
                        valueRange = 0.05f..1.0f,
                        modifier = Modifier.height(28.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = AppColors.Sky,
                            activeTrackColor = AppColors.Sky,
                            inactiveTrackColor = AppColors.SurfaceElevated
                        )
                    )
                    SliderEndpointsRow(
                        leftLabel = "Steady Hold",
                        rightLabel = "Instant Drop"
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderHeaderRow(
    title: String,
    valueText: String,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = AppColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Surface(
            color = AppColors.SurfaceElevated,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = valueText,
                color = accentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SliderEndpointsRow(
    leftLabel: String,
    rightLabel: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = leftLabel, color = AppColors.TextSecondary, fontSize = 10.sp)
        Text(text = rightLabel, color = AppColors.TextSecondary, fontSize = 10.sp)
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
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Row 1: Bluetooth Auto-Start + Devices button + Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "BT Auto-Start",
                        color = AppColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val summary = when {
                        !settings.autoStartOnBluetooth -> "Off • Tap Devices to pick"
                        settings.autoStartAnyAudioDevice -> "Any BT headphones"
                        settings.autoStartDeviceAddresses.isEmpty() -> "No device selected"
                        else -> "${settings.autoStartDeviceAddresses.size} headset(s) selected"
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
                        .padding(end = 6.dp)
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
            Text(
                text = if (checked) "ON" else "OFF",
                color = if (checked) AppColors.Amber else AppColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun AppGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        titleContentColor = AppColors.TextPrimary,
        textContentColor = AppColors.TextSecondary,
        title = {
            Column {
                Text(
                    text = "MotionVolume Guide",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.TextPrimary
                )
                Text(
                    text = "What each control does",
                    fontSize = 12.sp,
                    color = AppColors.TextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GuideItem(
                    title = "Live Meter & Motion (m/s²)",
                    accent = AppColors.Emerald,
                    body = "Shows your current headphone volume, Android volume step, and live linear acceleration / vibration energy. As you roll on the pallet mover, the bar fills and smoothly raises your headphone volume."
                )
                GuideItem(
                    title = "Presets (Pocket • Mounted • Smooth)",
                    accent = AppColors.Amber,
                    body = "One-tap tuning for how you carry your phone:\n• Pocket — balanced for carrying your phone in a pocket.\n• Mounted — lower sensitivity for higher vibration directly on equipment.\n• Smooth — higher sensitivity for quieter, smoother warehouse floors."
                )
                GuideItem(
                    title = "Volume Range",
                    accent = AppColors.Amber,
                    body = "Left handle sets your quiet/stopped volume (up to 100%). Right handle sets the max volume reached while driving at full motion."
                )
                GuideItem(
                    title = "+Boost (Amplify Up to 200%)",
                    accent = AppColors.Rose,
                    body = "Optional software amplifier (like VLC) using Android's LoudnessEnhancer / DynamicsProcessing soft-limiter. When ON, the Volume Range extends up to 200% (+10 dB). Hardware volume ramps to 100% first, then boost engages smoothly above 100% and turns off automatically when stopped or disconnected. Use cautiously to protect your hearing and avoid distortion."
                )
                GuideItem(
                    title = "Motion Sensitivity",
                    accent = AppColors.Sky,
                    body = "Controls how much movement is needed to reach max volume. Turn up if your phone is in a cushioned pocket or on smooth floors; turn down if bumpy floors max out volume too easily."
                )
                GuideItem(
                    title = "Drop-off Speed",
                    accent = AppColors.Sky,
                    body = "Controls how quickly volume glides back down when you slow or stop. Steady Hold prevents volume pumping across brief smooth patches; Instant Drop lowers volume right away when stopping."
                )
                GuideItem(
                    title = "BT Auto-Start & Devices",
                    accent = AppColors.Sky,
                    body = "Automatically starts MotionVolume when your Bluetooth headphones connect (and can auto-stop when they disconnect). Tap Devices to pick specific paired headsets or open Battery settings for silent background launch."
                )
                GuideItem(
                    title = "Headphones Only",
                    accent = AppColors.Amber,
                    body = "Safety guard that pauses adjustment whenever headphones are disconnected so your phone speaker never blasts unexpectedly."
                )
                GuideItem(
                    title = "Pocket Wake",
                    accent = AppColors.Amber,
                    body = "Keeps the accelerometer active while your screen is locked in your pocket. Automatically releases when stopped or when headphones disconnect."
                )
                GuideItem(
                    title = "Quick Settings Tile",
                    accent = AppColors.Emerald,
                    body = "Pull down your Android notification shade, tap Edit, and add the \"Motion Vol\" tile to toggle MotionVolume on/off with one tap."
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it", color = AppColors.Amber, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun GuideItem(
    title: String,
    accent: Color,
    body: String
) {
    Surface(
        color = AppColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = body,
                color = AppColors.TextPrimary,
                fontSize = 11.sp,
                lineHeight = 15.sp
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
