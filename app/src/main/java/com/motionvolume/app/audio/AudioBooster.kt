package com.motionvolume.app.audio

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build

/**
 * Optional headphone audio amplifier (100% -> 200%, mapped to 0 dB -> +15.0 dB / 1500 mB).
 *
 * Attaches to BOTH:
 * 1. Active media player audio sessions discovered via AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION
 *    (Spotify, YouTube Music, podcasts, etc.) — critical on Android 12-16 where Bluetooth A2DP
 *    offload often bypasses global session 0.
 * 2. Global output mix session 0 as a universal fallback for players that don't broadcast sessions.
 *
 * For each session, uses Android's LoudnessEnhancer (soft-clipping DRC built in), with an
 * automatic DynamicsProcessing + Limiter fallback on Android 9+.
 */
class AudioBooster {

    private class SessionEffect(
        var loudnessEnhancer: LoudnessEnhancer? = null,
        var dynamicsProcessing: DynamicsProcessing? = null,
        var initAttempted: Boolean = false
    ) {
        fun ensureInitialized(sessionId: Int): Boolean {
            if (loudnessEnhancer != null || dynamicsProcessing != null) return true
            if (initAttempted) return false
            initAttempted = true

            // Primary: LoudnessEnhancer
            try {
                val le = LoudnessEnhancer(sessionId)
                le.setTargetGain(0)
                le.enabled = false
                loudnessEnhancer = le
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
                        true
                    ).build()
                    val dp = DynamicsProcessing(0, sessionId, config)
                    val limiter = DynamicsProcessing.Limiter(
                        true,
                        true,
                        0,
                        2f,
                        60f,
                        6f,
                        -1.0f,
                        0f
                    )
                    dp.setLimiterAllChannelsTo(limiter)
                    dp.setInputGainAllChannelsTo(0f)
                    dp.enabled = false
                    dynamicsProcessing = dp
                    return true
                } catch (_: Exception) {
                    dynamicsProcessing = null
                }
            }
            return false
        }

        fun apply(sessionId: Int, gainMb: Int): Boolean {
            if (gainMb <= 0) {
                disable()
                return true
            }
            if (!ensureInitialized(sessionId)) return false

            loudnessEnhancer?.let { le ->
                return try {
                    le.setTargetGain(gainMb)
                    if (!le.enabled) le.enabled = true
                    true
                } catch (_: Exception) {
                    false
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dynamicsProcessing?.let { dp ->
                    return try {
                        dp.setInputGainAllChannelsTo(gainMb / 100f)
                        if (!dp.enabled) dp.enabled = true
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
            }
            return false
        }

        fun disable() {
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
        }

        fun release() {
            disable()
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
        }
    }

    private val globalEffect = SessionEffect()
    private val playerEffects = LinkedHashMap<Int, SessionEffect>()
    private var currentGainMb: Int = 0

    var isSupported: Boolean = true
        private set

    val trackedPlayerSessionCount: Int
        get() = playerEffects.size

    @Synchronized
    fun onAudioSessionOpened(sessionId: Int) {
        if (sessionId <= 0) return
        val effect = playerEffects.getOrPut(sessionId) { SessionEffect() }
        if (currentGainMb > 0) {
            effect.apply(sessionId, currentGainMb)
        }
    }

    @Synchronized
    fun onAudioSessionClosed(sessionId: Int) {
        if (sessionId <= 0) return
        playerEffects.remove(sessionId)?.release()
    }

    @Synchronized
    fun applyGainMb(gainMb: Int): Int {
        val clamped = gainMb.coerceIn(0, MAX_GAIN_MB)
        currentGainMb = clamped

        if (clamped == 0) {
            disableWithoutReleasing()
            return 0
        }

        var anyApplied = false
        // Prefer per-player sessions when known (avoids double-boosting with session 0)
        if (playerEffects.isNotEmpty()) {
            globalEffect.disable()
            for ((sid, eff) in playerEffects) {
                if (eff.apply(sid, clamped)) {
                    anyApplied = true
                }
            }
        }

        // Fall back to global session 0 if no player session succeeded
        if (!anyApplied) {
            if (globalEffect.apply(0, clamped)) {
                anyApplied = true
            }
        }

        isSupported = anyApplied
        if (!anyApplied) {
            currentGainMb = 0
            return 0
        }
        return clamped
    }

    @Synchronized
    fun disableWithoutReleasing() {
        globalEffect.disable()
        for (eff in playerEffects.values) {
            eff.disable()
        }
        currentGainMb = 0
    }

    @Synchronized
    fun release() {
        globalEffect.release()
        for (eff in playerEffects.values) {
            eff.release()
        }
        playerEffects.clear()
        currentGainMb = 0
    }

    companion object {
        // +15.0 dB = 1500 mB (clearly audible boost over warehouse noise even with Android DRC)
        const val MAX_GAIN_MB = 1500
    }
}
