package com.motionvolume.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.motionvolume.app.MainActivity
import com.motionvolume.app.R
import com.motionvolume.app.audio.AudioBooster
import com.motionvolume.app.audio.HeadphoneMonitor
import com.motionvolume.app.data.MotionVolumeStore
import com.motionvolume.app.engine.MotionVolumeEngine
import com.motionvolume.app.model.HeadphoneStatus
import com.motionvolume.app.model.MotionPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Lightweight Foreground Service that monitors linear acceleration at ~25 Hz,
 * tracks relative top-speed shift history, and smoothly adjusts STREAM_MUSIC headphone
 * volume (plus optional per-session / global AudioBooster above 100%).
 */
class MotionVolumeService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private lateinit var audioManager: AudioManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var headphoneMonitor: HeadphoneMonitor

    private var activeSensor: Sensor? = null
    private var usingLinearSensor: Boolean = true
    private var sensorRegistered: Boolean = false
    private var audioSessionReceiverRegistered: Boolean = false
    private var wakeLock: PowerManager.WakeLock? = null

    private val engine = MotionVolumeEngine()
    private val audioBooster = AudioBooster()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var isPaused: Boolean = false
    private var currentHeadphones: HeadphoneStatus = HeadphoneStatus()
    private var activeBoostMb: Int = 0

    private var lastUiEmitMs: Long = 0L
    private var lastHistoryEmitMs: Long = 0L
    private var lastNotificationMs: Long = 0L
    private var lastNotifiedSummary: String = ""

    private val audioSessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val sessionId = intent.getIntExtra(
                AudioEffect.EXTRA_AUDIO_SESSION,
                AudioEffect.ERROR_BAD_VALUE
            )
            if (sessionId <= 0) return

            when (action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    audioBooster.onAudioSessionOpened(sessionId)
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    audioBooster.onAudioSessionClosed(sessionId)
                }
            }
            MotionVolumeStore.updateServiceState {
                it.copy(boostSessionCount = audioBooster.trackedPlayerSessionCount)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        MotionVolumeStore.init(this)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val linear = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        if (linear != null) {
            activeSensor = linear
            usingLinearSensor = true
        } else {
            activeSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            usingLinearSensor = false
        }

        createNotificationChannel()
        registerAudioSessionReceiver()

        headphoneMonitor = HeadphoneMonitor(this) { status ->
            currentHeadphones = status
            MotionVolumeStore.updateServiceState {
                it.copy(headphoneStatus = status)
            }
            reconcileSensorState()
            refreshNotification(force = true)
        }
        headphoneMonitor.start()

        serviceScope.launch {
            MotionVolumeStore.settings.collectLatest { settings ->
                if (!settings.audioBoostEnabled) {
                    clearBoost()
                }
                reconcileSensorState()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                isPaused = !isPaused
                reconcileSensorState()
                refreshNotification(force = true)
                return START_STICKY
            }
            ACTION_START, null -> {
                isPaused = false
            }
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val currentIdx = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val maxIdx = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        engine.reset(initialVolumeIndex = currentIdx)
        clearBoost()

        MotionVolumeStore.updateServiceState {
            it.copy(
                isRunning = true,
                isPaused = isPaused,
                currentVolumeIndex = currentIdx,
                maxVolumeIndex = maxIdx,
                currentBoostMb = 0,
                boostSupported = audioBooster.isSupported,
                boostSessionCount = audioBooster.trackedPlayerSessionCount,
                headphoneStatus = currentHeadphones,
                usingLinearSensor = usingLinearSensor,
                speedHistory = MotionVolumeStore.historyTracker.snapshot(0f)
            )
        }

        reconcileSensorState()
        refreshNotification(force = true)
        requestTileRefresh()
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterSensor()
        unregisterAudioSessionReceiver()
        releaseWakeLock()
        audioBooster.release()
        activeBoostMb = 0
        headphoneMonitor.stop()
        serviceScope.cancel()

        MotionVolumeStore.updateServiceState {
            it.copy(
                isRunning = false,
                isPaused = false,
                phase = MotionPhase.OFF,
                motionLevel = 0f,
                instantMotionLevel = 0f,
                rmsAccelMs2 = 0f,
                currentBoostMb = 0,
                boostSessionCount = 0,
                speedHistory = MotionVolumeStore.historyTracker.snapshot(0f)
            )
        }
        requestTileRefresh()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerAudioSessionReceiver() {
        if (audioSessionReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(
            this,
            audioSessionReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        audioSessionReceiverRegistered = true
    }

    private fun unregisterAudioSessionReceiver() {
        if (!audioSessionReceiverRegistered) return
        try {
            unregisterReceiver(audioSessionReceiver)
        } catch (_: Exception) {
        }
        audioSessionReceiverRegistered = false
    }

    private fun clearBoost() {
        audioBooster.disableWithoutReleasing()
        activeBoostMb = 0
        engine.syncAppliedBoost(0)
        MotionVolumeStore.updateServiceState {
            it.copy(
                currentBoostMb = 0,
                boostSupported = audioBooster.isSupported,
                boostSessionCount = audioBooster.trackedPlayerSessionCount
            )
        }
    }

    private fun reconcileSensorState() {
        val settings = MotionVolumeStore.settings.value
        val canMonitor = !isPaused && (!settings.headphonesOnly || currentHeadphones.connected)

        if (canMonitor) {
            registerSensor()
            if (settings.keepAwakeInPocket) {
                acquireWakeLock()
            } else {
                releaseWakeLock()
            }
        } else {
            unregisterSensor()
            releaseWakeLock()
            clearBoost()

            val idlePhase = when {
                isPaused -> MotionPhase.OFF
                settings.headphonesOnly && !currentHeadphones.connected ->
                    MotionPhase.WAITING_FOR_HEADPHONES
                else -> MotionPhase.OFF
            }
            val currentIdx = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxIdx = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            MotionVolumeStore.updateServiceState {
                it.copy(
                    isPaused = isPaused,
                    phase = idlePhase,
                    motionLevel = 0f,
                    instantMotionLevel = 0f,
                    rmsAccelMs2 = 0f,
                    currentVolumeIndex = currentIdx,
                    maxVolumeIndex = maxIdx,
                    currentBoostMb = 0
                )
            }
        }
    }

    private fun registerSensor() {
        if (sensorRegistered) return
        val sensor = activeSensor ?: return
        val currentIdx = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        engine.reset(initialVolumeIndex = currentIdx)
        sensorManager.registerListener(
            this,
            sensor,
            SENSOR_SAMPLING_PERIOD_US,
            SENSOR_MAX_REPORT_LATENCY_US
        )
        sensorRegistered = true
    }

    private fun unregisterSensor() {
        if (!sensorRegistered) return
        sensorManager.unregisterListener(this)
        sensorRegistered = false
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "MotionVolume::AccelerometerLock"
        ).apply {
            setReferenceCounted(false)
            acquire(12L * 60L * 60L * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
        wakeLock = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.values.size < 3) return
        val settings = MotionVolumeStore.settings.value
        if (isPaused || (settings.headphonesOnly && !currentHeadphones.connected)) return

        val maxIdx = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentIdx = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

        val result = engine.processSample(
            x = event.values[0],
            y = event.values[1],
            z = event.values[2],
            timestampNanos = event.timestamp,
            includesGravity = !usingLinearSensor,
            settings = settings,
            maxStreamIndex = maxIdx,
            currentStreamIndex = currentIdx
        )

        val nowWallMs = System.currentTimeMillis()
        MotionVolumeStore.historyTracker.recordSample(
            rmsAccelMs2 = result.rmsAccelMs2,
            isMoving = result.phase == MotionPhase.MOVING,
            nowWallMs = nowWallMs
        )

        var appliedIdx = currentIdx
        if (result.shouldUpdateVolume) {
            try {
                audioManager.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    result.targetVolumeIndex,
                    0
                )
                appliedIdx = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                engine.syncAppliedVolume(appliedIdx)
            } catch (_: SecurityException) {
            }
        }

        if (result.shouldUpdateBoost) {
            activeBoostMb = if (settings.audioBoostEnabled) {
                audioBooster.applyGainMb(result.targetBoostMb)
            } else {
                audioBooster.disableWithoutReleasing()
                0
            }
            engine.syncAppliedBoost(activeBoostMb)
        }

        val nowMs = SystemClock.elapsedRealtime()
        val shouldEmitHistory = nowMs - lastHistoryEmitMs >= HISTORY_EMIT_INTERVAL_MS
        if (result.shouldUpdateVolume || result.shouldUpdateBoost || shouldEmitHistory || nowMs - lastUiEmitMs >= UI_EMIT_INTERVAL_MS) {
            lastUiEmitMs = nowMs
            val historySnapshot = if (shouldEmitHistory) {
                lastHistoryEmitMs = nowMs
                MotionVolumeStore.historyTracker.snapshot(result.rmsAccelMs2)
            } else {
                val prev = MotionVolumeStore.serviceState.value.speedHistory
                val peak = prev.sessionPeakMs2
                val relPct = if (peak >= 0.30f) {
                    ((result.rmsAccelMs2 / peak) * 100f).toInt().coerceIn(0, 100)
                } else 0
                prev.copy(relativeToPeakPercent = relPct)
            }

            MotionVolumeStore.updateServiceState {
                it.copy(
                    isRunning = true,
                    isPaused = false,
                    phase = result.phase,
                    motionLevel = result.smoothedLevel,
                    instantMotionLevel = result.instantLevel,
                    rmsAccelMs2 = result.rmsAccelMs2,
                    currentVolumeIndex = appliedIdx,
                    maxVolumeIndex = maxIdx,
                    currentBoostMb = activeBoostMb,
                    boostSupported = audioBooster.isSupported,
                    boostSessionCount = audioBooster.trackedPlayerSessionCount,
                    targetVolumePercent = result.targetVolumePercent,
                    headphoneStatus = currentHeadphones,
                    usingLinearSensor = usingLinearSensor,
                    speedHistory = historySnapshot
                )
            }
        }

        if (nowMs - lastNotificationMs >= NOTIFICATION_UPDATE_INTERVAL_MS) {
            refreshNotification(force = false)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun refreshNotification(force: Boolean) {
        val summary = buildNotificationContentText()
        if (!force && summary == lastNotifiedSummary) return
        lastNotifiedSummary = summary
        lastNotificationMs = SystemClock.elapsedRealtime()
        notificationManager.notify(NOTIFICATION_ID, buildNotification(summary))
    }

    private fun buildNotificationContentText(): String {
        val state = MotionVolumeStore.serviceState.value
        val settings = MotionVolumeStore.settings.value
        return when {
            isPaused -> "Paused • Tap Resume to re-enable"
            settings.headphonesOnly && !currentHeadphones.connected ->
                "Waiting for headphones to connect"
            else -> {
                val phaseText = when (state.phase) {
                    MotionPhase.MOVING -> "Moving"
                    MotionPhase.SLOWING -> "Slowing"
                    MotionPhase.STOPPED -> "Stopped"
                    else -> "Active"
                }
                val volText = if (state.currentBoostMb > 0) {
                    val db = state.currentBoostMb / 100f
                    String.format(Locale.US, "Vol %d%% (+%.1f dB)", state.effectiveVolumePercent, db)
                } else {
                    "Vol ${state.currentVolumePercent}%"
                }
                val deviceSuffix = if (currentHeadphones.connected) {
                    " • ${currentHeadphones.deviceName}"
                } else {
                    " • Speaker"
                }
                "$phaseText • $volText$deviceSuffix"
            }
        }
    }

    private fun buildNotification(contentText: String = buildNotificationContentText()): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MotionVolumeService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, MotionVolumeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_motion_volume)
            .setContentTitle("MotionVolume")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, if (isPaused) "Resume" else "Pause", pauseIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun requestTileRefresh() {
        try {
            TileService.requestListeningState(
                this,
                ComponentName(this, MotionVolumeTileService::class.java)
            )
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CHANNEL_ID = "motion_volume_channel"
        private const val NOTIFICATION_ID = 1001

        private const val SENSOR_SAMPLING_PERIOD_US = 40_000
        private const val SENSOR_MAX_REPORT_LATENCY_US = 100_000

        private const val UI_EMIT_INTERVAL_MS = 60L
        private const val HISTORY_EMIT_INTERVAL_MS = 1_000L
        private const val NOTIFICATION_UPDATE_INTERVAL_MS = 1_500L

        const val ACTION_START = "com.motionvolume.app.action.START"
        const val ACTION_STOP = "com.motionvolume.app.action.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.motionvolume.app.action.TOGGLE_PAUSE"

        fun start(context: Context) {
            val intent = Intent(context, MotionVolumeService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MotionVolumeService::class.java))
        }

        fun togglePause(context: Context) {
            val intent = Intent(context, MotionVolumeService::class.java).setAction(ACTION_TOGGLE_PAUSE)
            context.startService(intent)
        }
    }
}
