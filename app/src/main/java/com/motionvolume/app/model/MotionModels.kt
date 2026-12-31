package com.motionvolume.app.model

enum class MotionPreset(
    val label: String,
    val description: String,
    val sensitivity: Float,
    val responsiveness: Float
) {
    PALLET_POCKET(
        label = "Pocket",
        description = "Phone in pocket on a pallet mover",
        sensitivity = 0.65f,
        responsiveness = 0.60f
    ),
    PALLET_MOUNTED(
        label = "Mounted",
        description = "Phone mounted directly on equipment",
        sensitivity = 0.42f,
        responsiveness = 0.55f
    ),
    SMOOTH_FLOOR(
        label = "Smooth",
        description = "High sensitivity for quiet/smooth floors",
        sensitivity = 0.85f,
        responsiveness = 0.72f
    )
}

data class PairedBluetoothDevice(
    val name: String,
    val address: String,
    val isAudioDevice: Boolean
)

data class AppSettings(
    val minVolumePercent: Int = 35,
    val maxVolumePercent: Int = 80,
    val audioBoostEnabled: Boolean = false,
    val sensitivity: Float = MotionPreset.PALLET_POCKET.sensitivity,
    val responsiveness: Float = MotionPreset.PALLET_POCKET.responsiveness,
    val headphonesOnly: Boolean = true,
    val keepAwakeInPocket: Boolean = true,
    val autoStartOnBluetooth: Boolean = false,
    val autoStopOnBluetoothDisconnect: Boolean = true,
    val autoStartAnyAudioDevice: Boolean = true,
    val autoStartDeviceAddresses: Set<String> = emptySet()
) {
    val maxVolumeLimit: Int get() = if (audioBoostEnabled) MAX_BOOST_PERCENT else 100
    val safeMinPercent: Int get() = minVolumePercent.coerceIn(0, 100)
    val safeMaxPercent: Int get() = maxVolumePercent.coerceIn(safeMinPercent, maxVolumeLimit)

    companion object {
        const val MAX_BOOST_PERCENT = 200
    }
}

enum class MotionPhase {
    OFF,
    WAITING_FOR_HEADPHONES,
    STOPPED,
    MOVING,
    SLOWING
}

data class HeadphoneStatus(
    val connected: Boolean = false,
    val deviceName: String = "No headphones",
    val deviceTypeLabel: String = ""
)

data class ServiceState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val phase: MotionPhase = MotionPhase.OFF,
    val motionLevel: Float = 0f,          // Smoothed 0f..1f envelope driving volume
    val instantMotionLevel: Float = 0f,   // Instantaneous 0f..1f sensor reading
    val rmsAccelMs2: Float = 0f,          // Filtered linear acceleration RMS (m/s^2)
    val currentVolumeIndex: Int = 0,
    val maxVolumeIndex: Int = 15,
    val currentBoostMb: Int = 0,          // Active boost in millibels (0..1500)
    val boostSupported: Boolean = true,
    val boostSessionCount: Int = 0,
    val targetVolumePercent: Int = 35,
    val headphoneStatus: HeadphoneStatus = HeadphoneStatus(),
    val usingLinearSensor: Boolean = true,
    val speedHistory: com.motionvolume.app.engine.SpeedHistorySnapshot =
        com.motionvolume.app.engine.SpeedHistorySnapshot()
) {
    val currentVolumePercent: Int
        get() = if (maxVolumeIndex > 0) {
            ((currentVolumeIndex.toFloat() / maxVolumeIndex.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else 0

    val effectiveVolumePercent: Int
        get() = if (currentBoostMb > 0) {
            (100 + (currentBoostMb / 15f).toInt()).coerceIn(100, AppSettings.MAX_BOOST_PERCENT)
        } else {
            currentVolumePercent
        }
}
