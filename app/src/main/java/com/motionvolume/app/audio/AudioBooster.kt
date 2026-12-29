package com.motionvolume.app.audio

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build

/**
 * Optional global headphone audio amplifier (100% -> 200%, i.e. 0 dB -> +10 dB).
 *
 * Uses Android's built-in [LoudnessEnhancer] on global output mix session 0 (which includes
 * internal dynamic range compression / soft clipping inside AudioFlinger), with an automatic
 * fallback to [DynamicsProcessing] + Limiter on Android 9+ if LoudnessEnhancer is unavailable.
 *
 * Always keeps effects disabled at 0 mB and releases native resources immediately on pause,
 * stop, or headphone disconnect.
 */
class AudioBooster {

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var initAttempted: Boolean = false
    private var currentGainMb: Int = 0

    var isSupported: Boolean = true
        private set

    fun applyGainMb(gainMb: Int): Int {
        val clamped = gainMb.coerceIn(0, MAX_GAIN_MB)

        if (clamped == 0) {
            disableWithoutReleasing()
            currentGainMb = 0
            return 0
        }

        if (!ensureInitialized()) {
            currentGainMb = 0
            return 0
        }

        loudnessEnhancer?.let { le ->
            return try {
                le.setTargetGain(clamped)
                if (!le.enabled) le.enabled = true
                currentGainMb = clamped
                clamped
            } catch (_: Exception) {
                currentGainMb = 0
                0
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                return try {
                    val gainDb = clamped / 100f
                    dp.setInputGainAllChannelsTo(gainDb)
                    if (!dp.enabled) dp.enabled = true
                    currentGainMb = clamped
                    clamped
                } catch (_: Exception) {
                    currentGainMb = 0
                    0
                }
            }
        }

        currentGainMb = 0
        return 0
    }

    fun disableWithoutReleasing() {
        try {
            loudnessEnhancer?.let {
                it.setTargetGain(0)
                if (it.enabled) it.enabled = false
            }
        } catch (_: Exception) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                dynamicsProcessing?.let {
                    it.setInputGainAllChannelsTo(0f)
                    if (it.enabled) it.enabled = false
                }
            } catch (_: Exception) {
            }
        }
        currentGainMb = 0
    }

    fun release() {
        disableWithoutReleasing()
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        loudnessEnhancer = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                dynamicsProcessing?.release()
            } catch (_: Exception) {
            }
            dynamicsProcessing = null
        }
        initAttempted = false
        currentGainMb = 0
    }

    private fun ensureInitialized(): Boolean {
        if (loudnessEnhancer != null || dynamicsProcessing != null) return true
        if (initAttempted) return false
        initAttempted = true

        // Primary: Android LoudnessEnhancer on global audio session 0
        try {
            val le = LoudnessEnhancer(0)
            le.setTargetGain(0)
            le.enabled = false
            loudnessEnhancer = le
            isSupported = true
            return true
        } catch (_: Exception) {
            loudnessEnhancer = null
        }

        // Fallback (Android 9+): DynamicsProcessing with built-in anti-clipping Limiter
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false, 0,
                    false, 0,
                    false, 0,
                    true // enable limiter to protect headphones from harsh clipping
                ).build()
                val dp = DynamicsProcessing(0, 0, config)
                val limiter = DynamicsProcessing.Limiter(
                    true,   // inUse
                    true,   // enabled
                    0,      // linkGroup
                    2f,     // attackTimeMs
                    60f,    // releaseTimeMs
                    6f,     // ratio
                    -1.0f,  // thresholdDb
                    0f      // postGainDb
                )
                dp.setLimiterAllChannelsTo(limiter)
                dp.setInputGainAllChannelsTo(0f)
                dp.enabled = false
                dynamicsProcessing = dp
                isSupported = true
                return true
            } catch (_: Exception) {
                dynamicsProcessing = null
            }
        }

        isSupported = false
        return false
    }

    companion object {
        // +10.0 dB = 1000 mB (approx. 200% perceived loudness, matching VLC-style boost ceiling)
        const val MAX_GAIN_MB = 1000
    }
}
