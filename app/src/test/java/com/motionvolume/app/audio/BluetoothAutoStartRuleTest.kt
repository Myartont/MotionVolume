package com.motionvolume.app.audio

import com.motionvolume.app.model.AppSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothAutoStartRuleTest {

    @Test
    fun disabledAutoStartNeverMatches() {
        val settings = AppSettings(
            autoStartOnBluetooth = false,
            autoStartAnyAudioDevice = true
        )
        assertFalse(
            BluetoothHeadphoneHelper.matchesAutoStartRule(
                settings = settings,
                deviceAddress = "AA:BB:CC:DD:EE:FF",
                isAudioProfileOrClass = true
            )
        )
    }

    @Test
    fun anyAudioDeviceModeMatchesAudioOnly() {
        val settings = AppSettings(
            autoStartOnBluetooth = true,
            autoStartAnyAudioDevice = true
        )
        assertTrue(
            BluetoothHeadphoneHelper.matchesAutoStartRule(
                settings = settings,
                deviceAddress = "AA:BB:CC:DD:EE:FF",
                isAudioProfileOrClass = true
            )
        )
        assertFalse(
            BluetoothHeadphoneHelper.matchesAutoStartRule(
                settings = settings,
                deviceAddress = "AA:BB:CC:DD:EE:FF",
                isAudioProfileOrClass = false
            )
        )
    }

    @Test
    fun specificDeviceModeMatchesSelectedAddressCaseInsensitively() {
        val settings = AppSettings(
            autoStartOnBluetooth = true,
            autoStartAnyAudioDevice = false,
            autoStartDeviceAddresses = setOf("11:22:33:44:55:AA")
        )
        assertTrue(
            BluetoothHeadphoneHelper.matchesAutoStartRule(
                settings = settings,
                deviceAddress = "11:22:33:44:55:aa",
                isAudioProfileOrClass = true
            )
        )
        assertFalse(
            BluetoothHeadphoneHelper.matchesAutoStartRule(
                settings = settings,
                deviceAddress = "99:88:77:66:55:44",
                isAudioProfileOrClass = true
            )
        )
    }
}
