package com.motionvolume.app.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.motionvolume.app.model.HeadphoneStatus

/**
 * Monitors wired, USB-C, and Bluetooth headphone connections via AudioDeviceCallback
 * (zero polling, instant connect/disconnect notifications).
 */
class HeadphoneMonitor(
    context: Context,
    private val onStatusChanged: (HeadphoneStatus) -> Unit
) {
    private val audioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var registered = false

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            onStatusChanged(currentStatus())
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            onStatusChanged(currentStatus())
        }
    }

    fun start() {
        if (registered) return
        registered = true
        audioManager.registerAudioDeviceCallback(callback, mainHandler)
        onStatusChanged(currentStatus())
    }

    fun stop() {
        if (!registered) return
        registered = false
        audioManager.unregisterAudioDeviceCallback(callback)
    }

    fun currentStatus(): HeadphoneStatus {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        // Prefer Bluetooth / LE Audio / Wired / USB headphone outputs
        val matched = outputs.firstOrNull { isHeadphoneType(it.type) }
            ?: return HeadphoneStatus(connected = false, deviceName = "No headphones")

        val typeLabel = typeLabelFor(matched.type)
        val rawName = matched.productName?.toString()?.trim().orEmpty()
        val displayName = if (rawName.isNotEmpty() && !rawName.equals(Build.MODEL, ignoreCase = true)) {
            rawName
        } else {
            "$typeLabel Headphones"
        }
        return HeadphoneStatus(
            connected = true,
            deviceName = displayName,
            deviceTypeLabel = typeLabel
        )
    }

    companion object {
        fun isHeadphoneType(type: Int): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (type == AudioDeviceInfo.TYPE_BLE_HEADSET) return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (type == AudioDeviceInfo.TYPE_HEARING_AID) return true
            }
            return when (type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
                else -> false
            }
        }

        private fun typeLabelFor(type: Int): String {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                type == AudioDeviceInfo.TYPE_BLE_HEADSET
            ) {
                return "LE Audio"
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                type == AudioDeviceInfo.TYPE_HEARING_AID
            ) {
                return "Hearing Aid"
            }
            return when (type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth"
                AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C"
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired"
                else -> "Headphones"
            }
        }
    }
}
