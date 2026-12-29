package com.motionvolume.app.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.motionvolume.app.model.AppSettings
import com.motionvolume.app.model.PairedBluetoothDevice

object BluetoothHeadphoneHelper {

    fun hasBluetoothPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isAudioBluetoothClass(btClass: BluetoothClass?): Boolean {
        if (btClass == null) return false
        return btClass.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): List<PairedBluetoothDevice> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return emptyList()
        val adapter = btManager.adapter ?: return emptyList()
        val bonded = try {
            adapter.bondedDevices.orEmpty()
        } catch (_: SecurityException) {
            return emptyList()
        }

        return bonded.mapNotNull { device ->
            val address = device.address ?: return@mapNotNull null
            val name = device.name?.trim().takeUnless { it.isNullOrEmpty() } ?: address
            PairedBluetoothDevice(
                name = name,
                address = address,
                isAudioDevice = isAudioBluetoothClass(device.bluetoothClass)
            )
        }.sortedWith(
            compareByDescending<PairedBluetoothDevice> { it.isAudioDevice }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        )
    }

    @SuppressLint("MissingPermission")
    fun safeDeviceName(context: Context, device: BluetoothDevice?): String {
        if (device == null) return "Bluetooth Headphones"
        if (!hasBluetoothPermission(context)) return "Bluetooth Headphones"
        return try {
            device.name?.trim().takeUnless { it.isNullOrEmpty() } ?: "Bluetooth Headphones"
        } catch (_: SecurityException) {
            "Bluetooth Headphones"
        }
    }

    @SuppressLint("MissingPermission")
    fun safeIsAudioDevice(context: Context, device: BluetoothDevice?): Boolean {
        if (device == null || !hasBluetoothPermission(context)) return false
        return try {
            isAudioBluetoothClass(device.bluetoothClass)
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Pure matching rule for whether a connecting/disconnecting Bluetooth device
     * matches the user's Bluetooth auto-start configuration.
     */
    fun matchesAutoStartRule(
        settings: AppSettings,
        deviceAddress: String?,
        isAudioProfileOrClass: Boolean
    ): Boolean {
        if (!settings.autoStartOnBluetooth) return false
        return if (settings.autoStartAnyAudioDevice) {
            isAudioProfileOrClass
        } else {
            val addr = deviceAddress?.uppercase() ?: return false
            settings.autoStartDeviceAddresses.any { it.equals(addr, ignoreCase = true) }
        }
    }
}
