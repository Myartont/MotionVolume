package com.motionvolume.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motionvolume.app.engine.SpeedHistorySnapshot
import com.motionvolume.app.model.AppSettings
import com.motionvolume.app.model.HeadphoneStatus
import com.motionvolume.app.model.MotionPhase
import com.motionvolume.app.model.MotionPreset
import com.motionvolume.app.model.PairedBluetoothDevice
import com.motionvolume.app.model.ServiceState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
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
    onOpenBatterySettings: () -> Unit,
    onResetSpeedHistory: () -> Unit,
    onMatchSensitivityToPeak: (Float) -> Unit
) {
    val activeHeadphones = if (state.isRunning) state.headphoneStatus else liveHeadphones
    var showBluetoothDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showSpeedHistoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        HeaderRow(
            headphoneStatus = activeHeadphones,
            onOpenInfo = { showInfoDialog = true }
        )

        LiveStatusCard(
            state = state,
            settings = settings,
            onToggleService = onToggleService,
            onOpenSpeedHistory = { showSpeedHistoryDialog = true }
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

    if (showSpeedHistoryDialog) {
        ShiftSpeedHistoryDialog(
            state = state,
            onReset = onResetSpeedHistory,
            onMatchSensitivity = { peak ->
                onMatchSensitivityToPeak(peak)
                showSpeedHistoryDialog = false
            },
            onDismiss = { showSpeedHistoryDialog = false }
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
    onToggleService: () -> Unit,
    onOpenSpeedHistory: () -> Unit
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

    val history = state.speedHistory
    val hasPeak = history.sessionPeakMs2 >= 0.30f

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
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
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
                            fontSize = 32.sp,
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
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }

                // Tappable live motion + top speed telemetry pill
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSpeedHistory),
                    color = AppColors.SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AppColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = if (hasPeak) {
                                "TOP ${String.format(Locale.US, "%.2f", history.sessionPeakMs2)}"
                            } else {
                                "MOTION"
                            },
                            color = if (hasPeak) AppColors.Amber else AppColors.TextSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = String.format(Locale.US, "%.2f", state.rmsAccelMs2),
                                color = AppColors.TextPrimary,
                                fontSize = 18.sp,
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

            // Live Relative Speed Sparkline (tap to inspect full shift history)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                LiveSpeedSparkline(
                    samples = history.recentOneSecBuckets.takeLast(60),
                    peakMs2 = history.sessionPeakMs2,
                    liveMotionFraction = animatedMotion,
                    onClick = onOpenSpeedHistory
                )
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
                        text = if (hasPeak) {
                            "${history.relativeToPeakPercent}% of top • Tap history"
                        } else {
                            "Tap for speed history"
                        },
                        color = AppColors.Sky,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(onClick = onOpenSpeedHistory)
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
                    .height(44.dp),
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
private fun LiveSpeedSparkline(
    samples: List<Float>,
    peakMs2: Float,
    liveMotionFraction: Float,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = AppColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AppColors.Border.copy(alpha = 0.8f))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            // Top-speed reference line
            drawLine(
                color = AppColors.Amber.copy(alpha = if (peakMs2 >= 0.30f) 0.55f else 0.22f),
                start = Offset(0f, 1f),
                end = Offset(w, 1f),
                strokeWidth = 1.5f,
                pathEffect = dash
            )

            // Midpoint 50% line
            drawLine(
                color = AppColors.Border.copy(alpha = 0.45f),
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 1f
            )

            if (samples.size >= 2 && peakMs2 >= 0.30f) {
                val scaleMax = max(peakMs2, 0.5f)
                val stepX = w / (samples.size - 1).coerceAtLeast(1)

                val linePath = Path()
                val fillPath = Path()
                var lastX = 0f
                var lastY = h

                samples.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val norm = (value / scaleMax).coerceIn(0f, 1f)
                    val y = h - (norm * (h - 2f)) - 1f
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    lastX = x
                    lastY = y
                }
                fillPath.lineTo(lastX, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            AppColors.Amber.copy(alpha = 0.32f),
                            AppColors.Sky.copy(alpha = 0.05f)
                        )
                    )
                )
                drawPath(
                    path = linePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(AppColors.Sky, AppColors.Amber, AppColors.Emerald)
                    ),
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(
                    color = AppColors.Emerald,
                    radius = 3.5f,
                    center = Offset(lastX, lastY)
                )
            } else if (liveMotionFraction > 0.005f) {
                // Before history builds up, draw live motion bar cleanly inside track
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(AppColors.Sky, AppColors.Amber, AppColors.Emerald)
                    ),
                    start = Offset(0f, h - 3f),
                    end = Offset(w * liveMotionFraction, h - 3f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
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
                        .height(33.dp)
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
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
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
                        modifier = Modifier.height(27.dp),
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
                            (settings.safeMaxPercent - 100) * 0.15f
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
                        modifier = Modifier.height(27.dp),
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
                        modifier = Modifier.height(27.dp),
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
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
            .height(35.dp)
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

private enum class HistoryWindow(val label: String) {
    TWO_MIN("2m"),
    FIFTEEN_MIN("15m"),
    SHIFT("Shift")
}

@Composable
private fun ShiftSpeedHistoryDialog(
    state: ServiceState,
    onReset: () -> Unit,
    onMatchSensitivity: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val history = state.speedHistory
    var window by remember { mutableStateOf(HistoryWindow.FIFTEEN_MIN) }

    val plotData: List<Float> = when (window) {
        HistoryWindow.TWO_MIN -> history.recentOneSecBuckets
        HistoryWindow.FIFTEEN_MIN -> history.shiftBuckets.takeLast(60)
        HistoryWindow.SHIFT -> history.shiftBuckets
    }

    val peakTimeLabel = remember(history.sessionPeakTimeMs) {
        if (history.sessionPeakTimeMs > 0L) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(history.sessionPeakTimeMs))
        } else {
            "--"
        }
    }

    val activeDurationLabel = remember(history.movingSeconds) {
        val mins = history.movingSeconds / 60L
        val secs = history.movingSeconds % 60L
        when {
            mins >= 60L -> "${mins / 60}h ${mins % 60}m"
            mins > 0L -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        titleContentColor = AppColors.TextPrimary,
        textContentColor = AppColors.TextSecondary,
        title = {
            Column {
                Text(
                    text = "Relative Speed Over Time",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.TextPrimary
                )
                Text(
                    text = "Compared against your recorded shift top speed",
                    fontSize = 11.sp,
                    color = AppColors.TextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 3 Stat Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatBox(
                        label = "NOW",
                        value = "${history.relativeToPeakPercent}%",
                        sub = String.format(Locale.US, "%.2f m/s²", state.rmsAccelMs2),
                        accent = AppColors.Emerald,
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        label = "SHIFT TOP",
                        value = String.format(Locale.US, "%.2f", history.sessionPeakMs2),
                        sub = "at $peakTimeLabel",
                        accent = AppColors.Amber,
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        label = "MOVING",
                        value = activeDurationLabel,
                        sub = "15m ${String.format(Locale.US, "%.2f", history.recentPeakMs2)}",
                        accent = AppColors.Sky,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Timeframe Selector
                Surface(
                    color = AppColors.SurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AppColors.Border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        HistoryWindow.entries.forEach { w ->
                            val selected = w == window
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) AppColors.AmberDark else Color.Transparent)
                                    .clickable { window = w },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = w.label,
                                    color = if (selected) AppColors.Amber else AppColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Timeline Chart
                ShiftTimelineChart(
                    samples = plotData,
                    sessionPeakMs2 = history.sessionPeakMs2,
                    window = window,
                    shiftStartTimeMs = history.shiftStartTimeMs
                )

                // Optional one-tap sensitivity calibration to recorded top speed
                if (history.sessionPeakMs2 >= 0.40f) {
                    OutlinedButton(
                        onClick = { onMatchSensitivity(history.sessionPeakMs2) },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, AppColors.Sky),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Tune Sensitivity to My Top Speed (${String.format(Locale.US, "%.2f", history.sessionPeakMs2)} m/s²)",
                            color = AppColors.Sky,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onReset) {
                Text("Reset Peak", color = AppColors.Rose)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = AppColors.Amber, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = AppColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = AppColors.TextSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            Text(
                text = value,
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
            Text(
                text = sub,
                color = AppColors.TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShiftTimelineChart(
    samples: List<Float>,
    sessionPeakMs2: Float,
    window: HistoryWindow,
    shiftStartTimeMs: Long
) {
    val startLabel = when (window) {
        HistoryWindow.TWO_MIN -> "-2m"
        HistoryWindow.FIFTEEN_MIN -> "-15m"
        HistoryWindow.SHIFT -> if (shiftStartTimeMs > 0L) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(shiftStartTimeMs))
        } else {
            "Start"
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "100% TOP (${String.format(Locale.US, "%.2f", sessionPeakMs2)} m/s²)",
                    color = AppColors.Amber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${samples.size} pts",
                    color = AppColors.TextSecondary,
                    fontSize = 10.sp
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(135.dp),
                contentAlignment = Alignment.Center
            ) {
                if (samples.size < 2 || sessionPeakMs2 < 0.30f) {
                    Text(
                        text = "Start MotionVolume and drive to record your relative speed over time.",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val scaleMax = max(sessionPeakMs2, 0.5f)
                        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

                        // 100% TOP line
                        drawLine(
                            color = AppColors.Amber.copy(alpha = 0.65f),
                            start = Offset(0f, 4f),
                            end = Offset(w, 4f),
                            strokeWidth = 2f,
                            pathEffect = dash
                        )
                        // 50% line
                        drawLine(
                            color = AppColors.Border.copy(alpha = 0.7f),
                            start = Offset(0f, h * 0.5f),
                            end = Offset(w, h * 0.5f),
                            strokeWidth = 1.5f
                        )
                        // 0% baseline
                        drawLine(
                            color = AppColors.Border,
                            start = Offset(0f, h - 1f),
                            end = Offset(w, h - 1f),
                            strokeWidth = 1.5f
                        )

                        // Downsample if very long shift (> 180 points) preserving peaks
                        val displayPts: List<Float> = if (samples.size > 180) {
                            val stride = samples.size / 180f
                            List(180) { i ->
                                val from = (i * stride).toInt().coerceIn(0, samples.lastIndex)
                                val to = ((i + 1) * stride).toInt().coerceIn(from + 1, samples.size)
                                var bucketMax = 0f
                                for (k in from until to) {
                                    if (samples[k] > bucketMax) bucketMax = samples[k]
                                }
                                bucketMax
                            }
                        } else {
                            samples
                        }

                        val stepX = w / (displayPts.size - 1).coerceAtLeast(1)
                        val linePath = Path()
                        val fillPath = Path()

                        var bestIdx = 0
                        var bestVal = -1f
                        var bestOffset = Offset.Zero
                        var lastX = 0f

                        displayPts.forEachIndexed { idx, value ->
                            val x = idx * stepX
                            val norm = (value / scaleMax).coerceIn(0f, 1f)
                            val y = h - 4f - (norm * (h - 10f))
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                fillPath.moveTo(x, h - 1f)
                                fillPath.lineTo(x, y)
                            } else {
                                linePath.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                            if (value > bestVal) {
                                bestVal = value
                                bestIdx = idx
                                bestOffset = Offset(x, y)
                            }
                            lastX = x
                        }
                        fillPath.lineTo(lastX, h - 1f)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    AppColors.Amber.copy(alpha = 0.35f),
                                    AppColors.Sky.copy(alpha = 0.04f)
                                )
                            )
                        )
                        drawPath(
                            path = linePath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(AppColors.Sky, AppColors.Amber, AppColors.Emerald)
                            ),
                            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        // Highlight peak point in this window
                        if (bestVal > 0f && bestIdx >= 0) {
                            drawCircle(
                                color = AppColors.Amber.copy(alpha = 0.3f),
                                radius = 10f,
                                center = bestOffset
                            )
                            drawCircle(
                                color = AppColors.Amber,
                                radius = 4.5f,
                                center = bestOffset
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = startLabel, color = AppColors.TextSecondary, fontSize = 10.sp)
                Text(text = "50% mid", color = AppColors.TextSecondary, fontSize = 10.sp)
                Text(text = "Now", color = AppColors.TextSecondary, fontSize = 10.sp)
            }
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
                    title = "Live Speed Graph & Top Speed History",
                    accent = AppColors.Emerald,
                    body = "Shows your live motion over the last 60 seconds relative to your shift top speed (dashed amber line). Tap the graph or the TOP/MOTION readout to open your 2m, 15m, and full Shift timeline, reset your peak, or one-tap tune Sensitivity to match your top speed."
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
                    body = "Optional software amplifier (up to +15 dB) that attaches to both your music app's audio session (Spotify, YouTube Music, podcasts) and the system output mix. Tip: Start MotionVolume before pressing Play (or pause/resume playback once) so your player registers its audio session. Some Bluetooth headsets with Absolute Volume may still limit software boost."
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
                    title = "Headphones Only & Pocket Wake",
                    accent = AppColors.Amber,
                    body = "• Headphones Only pauses adjustment when headphones disconnect so your phone speaker never blasts.\n• Pocket Wake keeps the accelerometer running with the screen locked (released automatically when stopped or disconnected)."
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
