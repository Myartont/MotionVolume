package com.motionvolume.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motionvolume.app.audio.BluetoothHeadphoneHelper
import com.motionvolume.app.audio.HeadphoneMonitor
import com.motionvolume.app.data.MotionVolumeStore
import com.motionvolume.app.model.HeadphoneStatus
import com.motionvolume.app.model.PairedBluetoothDevice
import com.motionvolume.app.service.MotionVolumeService
import com.motionvolume.app.ui.MotionVolumeScreen
import com.motionvolume.app.ui.MotionVolumeTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private lateinit var headphoneMonitor: HeadphoneMonitor
    private val liveHeadphones = MutableStateFlow(HeadphoneStatus())
    private val hasBluetoothPermission = MutableStateFlow(false)
    private val isBatteryUnrestricted = MutableStateFlow(false)
    private val pairedDevices = MutableStateFlow<List<PairedBluetoothDevice>>(emptyList())

    private var startAfterPermission = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (startAfterPermission) {
            startAfterPermission = false
            MotionVolumeService.start(this)
        }
    }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        refreshBluetoothAndBatteryState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        MotionVolumeStore.init(this)

        headphoneMonitor = HeadphoneMonitor(this) { status ->
            liveHeadphones.value = status
        }

        refreshBluetoothAndBatteryState()

        setContent {
            val settings by MotionVolumeStore.settings.collectAsStateWithLifecycle()
            val serviceState by MotionVolumeStore.serviceState.collectAsStateWithLifecycle()
            val headphones by liveHeadphones.collectAsStateWithLifecycle()
            val btPermGranted by hasBluetoothPermission.collectAsStateWithLifecycle()
            val batteryOk by isBatteryUnrestricted.collectAsStateWithLifecycle()
            val devices by pairedDevices.collectAsStateWithLifecycle()

            MotionVolumeTheme {
                MotionVolumeScreen(
                    settings = settings,
                    state = serviceState,
                    liveHeadphones = headphones,
                    hasBluetoothPermission = btPermGranted,
                    isBatteryUnrestricted = batteryOk,
                    pairedDevices = devices,
                    onToggleService = { handleToggleService() },
                    onVolumeRangeChange = { minPct, maxPct ->
                        MotionVolumeStore.updateSettings {
                            it.copy(minVolumePercent = minPct, maxVolumePercent = maxPct)
                        }
                    },
                    onAudioBoostChange = { enabled ->
                        MotionVolumeStore.updateSettings { current ->
                            val newMax = if (!enabled) {
                                current.maxVolumePercent.coerceAtMost(100)
                            } else {
                                current.maxVolumePercent
                            }
                            current.copy(
                                audioBoostEnabled = enabled,
                                maxVolumePercent = newMax
                            )
                        }
                    },
                    onSensitivityChange = { sens ->
                        MotionVolumeStore.updateSettings { it.copy(sensitivity = sens) }
                    },
                    onResponsivenessChange = { resp ->
                        MotionVolumeStore.updateSettings { it.copy(responsiveness = resp) }
                    },
                    onSelectPreset = { preset ->
                        MotionVolumeStore.applyPreset(preset)
                    },
                    onHeadphonesOnlyChange = { enabled ->
                        MotionVolumeStore.updateSettings { it.copy(headphonesOnly = enabled) }
                    },
                    onKeepAwakeChange = { enabled ->
                        MotionVolumeStore.updateSettings { it.copy(keepAwakeInPocket = enabled) }
                    },
                    onAutoStartBluetoothChange = { enabled ->
                        MotionVolumeStore.updateSettings { it.copy(autoStartOnBluetooth = enabled) }
                        if (enabled && !BluetoothHeadphoneHelper.hasBluetoothPermission(this)) {
                            requestBluetoothPermission()
                        } else {
                            refreshBluetoothAndBatteryState()
                        }
                    },
                    onAutoStopBluetoothChange = { enabled ->
                        MotionVolumeStore.updateSettings {
                            it.copy(autoStopOnBluetoothDisconnect = enabled)
                        }
                    },
                    onAutoStartAnyAudioChange = { anyAudio ->
                        MotionVolumeStore.updateSettings {
                            it.copy(autoStartAnyAudioDevice = anyAudio)
                        }
                        if (!anyAudio && !BluetoothHeadphoneHelper.hasBluetoothPermission(this)) {
                            requestBluetoothPermission()
                        } else {
                            refreshBluetoothAndBatteryState()
                        }
                    },
                    onToggleAutoStartDevice = { address ->
                        MotionVolumeStore.toggleAutoStartDevice(address)
                    },
                    onRequestBluetoothPermission = { requestBluetoothPermission() },
                    onRefreshPairedDevices = { refreshBluetoothAndBatteryState() },
                    onOpenBatterySettings = { openBatterySettings() },
                    onResetSpeedHistory = { MotionVolumeStore.resetSpeedHistory() },
                    onMatchSensitivityToPeak = { peakMs2 ->
                        val matched = com.motionvolume.app.engine.MotionHistoryTracker
                            .sensitivityForPeak(peakMs2)
                        MotionVolumeStore.updateSettings { it.copy(sensitivity = matched) }
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        headphoneMonitor.start()
        refreshBluetoothAndBatteryState()
    }

    override fun onStop() {
        headphoneMonitor.stop()
        super.onStop()
    }

    private fun refreshBluetoothAndBatteryState() {
        val granted = BluetoothHeadphoneHelper.hasBluetoothPermission(this)
        hasBluetoothPermission.value = granted
        isBatteryUnrestricted.value = BluetoothHeadphoneHelper.isIgnoringBatteryOptimizations(this)
        pairedDevices.value = if (granted) {
            BluetoothHeadphoneHelper.getPairedDevices(this)
        } else {
            emptyList()
        }
    }

    private fun requestBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    private fun openBatterySettings() {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun handleToggleService() {
        if (MotionVolumeStore.serviceState.value.isRunning) {
            MotionVolumeService.stop(this)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                startAfterPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }

        MotionVolumeService.start(this)
    }
}
