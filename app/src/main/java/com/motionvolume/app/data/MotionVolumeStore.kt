package com.motionvolume.app.data

import android.content.Context
import android.content.SharedPreferences
import com.motionvolume.app.model.AppSettings
import com.motionvolume.app.model.MotionPreset
import com.motionvolume.app.model.ServiceState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lightweight singleton state & settings holder shared between MainActivity,
 * MotionVolumeService, MotionVolumeTileService, and BluetoothAutoStartReceiver.
 */
object MotionVolumeStore {

    private const val PREFS_NAME = "motion_volume_prefs"
    private const val KEY_MIN_VOL = "min_volume_percent"
    private const val KEY_MAX_VOL = "max_volume_percent"
    private const val KEY_AUDIO_BOOST = "audio_boost_enabled"
    private const val KEY_SENSITIVITY = "sensitivity"
    private const val KEY_RESPONSIVENESS = "responsiveness"
    private const val KEY_HEADPHONES_ONLY = "headphones_only"
    private const val KEY_KEEP_AWAKE = "keep_awake_in_pocket"
    private const val KEY_AUTO_START_BT = "auto_start_bt"
    private const val KEY_AUTO_STOP_BT = "auto_stop_bt"
    private const val KEY_AUTO_START_ANY = "auto_start_any_audio"
    private const val KEY_AUTO_START_DEVICES = "auto_start_device_addresses"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _serviceState = MutableStateFlow(ServiceState())
    val serviceState: StateFlow<ServiceState> = _serviceState.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = sp
            val boostEnabled = sp.getBoolean(KEY_AUDIO_BOOST, false)
            val maxLimit = if (boostEnabled) AppSettings.MAX_BOOST_PERCENT else 100
            val savedMin = sp.getInt(KEY_MIN_VOL, 35).coerceIn(0, 100)
            val savedMax = sp.getInt(KEY_MAX_VOL, 80).coerceIn(savedMin, maxLimit)
            val savedDevices = sp.getStringSet(KEY_AUTO_START_DEVICES, emptySet())
                ?.toSet()
                ?: emptySet()
            _settings.value = AppSettings(
                minVolumePercent = savedMin,
                maxVolumePercent = savedMax,
                audioBoostEnabled = boostEnabled,
                sensitivity = sp.getFloat(KEY_SENSITIVITY, MotionPreset.PALLET_POCKET.sensitivity)
                    .coerceIn(0f, 1f),
                responsiveness = sp.getFloat(KEY_RESPONSIVENESS, MotionPreset.PALLET_POCKET.responsiveness)
                    .coerceIn(0f, 1f),
                headphonesOnly = sp.getBoolean(KEY_HEADPHONES_ONLY, true),
                keepAwakeInPocket = sp.getBoolean(KEY_KEEP_AWAKE, true),
                autoStartOnBluetooth = sp.getBoolean(KEY_AUTO_START_BT, false),
                autoStopOnBluetoothDisconnect = sp.getBoolean(KEY_AUTO_STOP_BT, true),
                autoStartAnyAudioDevice = sp.getBoolean(KEY_AUTO_START_ANY, true),
                autoStartDeviceAddresses = savedDevices
            )
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value).let { s ->
            val maxLimit = if (s.audioBoostEnabled) AppSettings.MAX_BOOST_PERCENT else 100
            val minV = s.minVolumePercent.coerceIn(0, 100)
            val maxV = s.maxVolumePercent.coerceIn(minV, maxLimit)
            s.copy(
                minVolumePercent = minV,
                maxVolumePercent = maxV,
                sensitivity = s.sensitivity.coerceIn(0f, 1f),
                responsiveness = s.responsiveness.coerceIn(0f, 1f),
                autoStartDeviceAddresses = s.autoStartDeviceAddresses.toSet()
            )
        }
        _settings.value = updated
        prefs?.edit()
            ?.putInt(KEY_MIN_VOL, updated.minVolumePercent)
            ?.putInt(KEY_MAX_VOL, updated.maxVolumePercent)
            ?.putBoolean(KEY_AUDIO_BOOST, updated.audioBoostEnabled)
            ?.putFloat(KEY_SENSITIVITY, updated.sensitivity)
            ?.putFloat(KEY_RESPONSIVENESS, updated.responsiveness)
            ?.putBoolean(KEY_HEADPHONES_ONLY, updated.headphonesOnly)
            ?.putBoolean(KEY_KEEP_AWAKE, updated.keepAwakeInPocket)
            ?.putBoolean(KEY_AUTO_START_BT, updated.autoStartOnBluetooth)
            ?.putBoolean(KEY_AUTO_STOP_BT, updated.autoStopOnBluetoothDisconnect)
            ?.putBoolean(KEY_AUTO_START_ANY, updated.autoStartAnyAudioDevice)
            ?.putStringSet(KEY_AUTO_START_DEVICES, HashSet(updated.autoStartDeviceAddresses))
            ?.apply()
    }

    fun toggleAutoStartDevice(address: String) {
        updateSettings { current ->
            val next = current.autoStartDeviceAddresses.toMutableSet()
            if (!next.add(address)) {
                next.remove(address)
            }
            current.copy(
                autoStartAnyAudioDevice = false,
                autoStartDeviceAddresses = next
            )
        }
    }

    fun applyPreset(preset: MotionPreset) {
        updateSettings {
            it.copy(
                sensitivity = preset.sensitivity,
                responsiveness = preset.responsiveness
            )
        }
    }

    val historyTracker = com.motionvolume.app.engine.MotionHistoryTracker()

    fun resetSpeedHistory() {
        historyTracker.reset(System.currentTimeMillis())
        _serviceState.update {
            it.copy(speedHistory = historyTracker.snapshot(0f))
        }
    }

    fun updateServiceState(transform: (ServiceState) -> ServiceState) {
        _serviceState.update(transform)
    }
}
