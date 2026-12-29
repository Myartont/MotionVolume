package com.motionvolume.app.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.motionvolume.app.R
import com.motionvolume.app.audio.BluetoothHeadphoneHelper
import com.motionvolume.app.audio.HeadphoneMonitor
import com.motionvolume.app.data.MotionVolumeStore

/**
 * Listens for Bluetooth headphone connect/disconnect broadcasts and automatically
 * starts (or stops) MotionVolumeService for the user's configured headphones.
 */
class BluetoothAutoStartReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        MotionVolumeStore.init(context)
        val settings = MotionVolumeStore.settings.value
        if (!settings.autoStartOnBluetooth) return

        val device = extractDevice(intent)
        val address = device?.address

        val isAudioProfileBroadcast =
            action == BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED ||
                action == BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED
        val isAudioDevice = isAudioProfileBroadcast ||
            BluetoothHeadphoneHelper.safeIsAudioDevice(context, device)

        val matched = BluetoothHeadphoneHelper.matchesAutoStartRule(
            settings = settings,
            deviceAddress = address,
            isAudioProfileOrClass = isAudioDevice
        )
        if (!matched) return

        when (action) {
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(
                    BluetoothProfile.EXTRA_STATE,
                    BluetoothProfile.STATE_DISCONNECTED
                )
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> handleConnected(context, device)
                    BluetoothProfile.STATE_DISCONNECTED -> handleDisconnected(context)
                }
            }
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                handleConnected(context, device)
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                handleDisconnected(context)
            }
        }
    }

    private fun handleConnected(context: Context, device: BluetoothDevice?) {
        if (MotionVolumeStore.serviceState.value.isRunning) return

        try {
            MotionVolumeService.start(context)
            cancelPromptNotification(context)
        } catch (e: Exception) {
            val blockedByBgFgs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is ForegroundServiceStartNotAllowedException
            if (blockedByBgFgs || e is IllegalStateException) {
                // Gracefully prompt with a 1-tap notification if Android restricted background FGS start
                val name = BluetoothHeadphoneHelper.safeDeviceName(context, device)
                postTapToStartNotification(context, name)
            }
        }
    }

    private fun handleDisconnected(context: Context) {
        val settings = MotionVolumeStore.settings.value
        if (!settings.autoStopOnBluetoothDisconnect) return
        if (!MotionVolumeStore.serviceState.value.isRunning) return

        // Only stop if no other headphone output remains connected
        val remaining = HeadphoneMonitor(context) {}.currentStatus()
        if (!remaining.connected) {
            MotionVolumeService.stop(context)
        }
    }

    @Suppress("DEPRECATION")
    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private fun postTapToStartNotification(context: Context, deviceName: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            PROMPT_CHANNEL_ID,
            "Bluetooth Auto-Start Prompt",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        nm.createNotificationChannel(channel)

        val startIntent = Intent(context, MotionVolumeService::class.java)
            .setAction(MotionVolumeService.ACTION_START)
        val pendingStart = PendingIntent.getForegroundService(
            context,
            40,
            startIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, PROMPT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_motion_volume)
            .setContentTitle("$deviceName connected")
            .setContentText("Tap to start MotionVolume (set Battery to Unrestricted for automatic launch)")
            .setAutoCancel(true)
            .setContentIntent(pendingStart)
            .addAction(0, "Start Now", pendingStart)
            .build()

        nm.notify(PROMPT_NOTIFICATION_ID, notification)
    }

    private fun cancelPromptNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(PROMPT_NOTIFICATION_ID)
    }

    companion object {
        private const val PROMPT_CHANNEL_ID = "motion_volume_bt_prompt"
        private const val PROMPT_NOTIFICATION_ID = 1002
    }
}
