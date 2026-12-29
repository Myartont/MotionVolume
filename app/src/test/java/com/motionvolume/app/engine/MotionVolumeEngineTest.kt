package com.motionvolume.app.engine

import com.motionvolume.app.model.AppSettings
import com.motionvolume.app.model.MotionPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class MotionVolumeEngineTest {

    private val defaultSettings = AppSettings(
        minVolumePercent = 30,
        maxVolumePercent = 80,
        sensitivity = 0.65f,
        responsiveness = 0.65f
    )

    private val maxStreamIdx = 15

    @Test
    fun stationaryPhoneStaysAtIdleVolume() {
        val engine = MotionVolumeEngine()
        var currentVol = 5 // ~33%
        var tNs = 1_000_000_000L
        val stepNs = 40_000_000L // 25 Hz

        var lastResult: MotionStepResult? = null
        repeat(75) { // 3 seconds of tiny sensor noise
            val res = engine.processSample(
                x = 0.03f,
                y = -0.02f,
                z = 0.04f,
                timestampNanos = tNs,
                includesGravity = false,
                settings = defaultSettings,
                maxStreamIndex = maxStreamIdx,
                currentStreamIndex = currentVol
            )
            if (res.shouldUpdateVolume) {
                currentVol = res.targetVolumeIndex
            }
            lastResult = res
            tNs += stepNs
        }

        val finalRes = lastResult!!
        assertEquals(MotionPhase.STOPPED, finalRes.phase)
        assertEquals(0f, finalRes.smoothedLevel, 0.01f)
        assertEquals(30, finalRes.targetVolumePercent)
        assertEquals(5, currentVol) // 30% of 15 = 4.5 -> 5
    }

    @Test
    fun rawAccelerometerGravityIsFilteredOutWhenStationary() {
        val engine = MotionVolumeEngine()
        var currentVol = 5
        var tNs = 1_000_000_000L
        val stepNs = 40_000_000L

        var lastResult: MotionStepResult? = null
        repeat(50) { // Phone sitting flat with 9.81 m/s^2 gravity on Z
            val res = engine.processSample(
                x = 0.0f,
                y = 0.0f,
                z = 9.81f,
                timestampNanos = tNs,
                includesGravity = true,
                settings = defaultSettings,
                maxStreamIndex = maxStreamIdx,
                currentStreamIndex = currentVol
            )
            if (res.shouldUpdateVolume) currentVol = res.targetVolumeIndex
            lastResult = res
            tNs += stepNs
        }

        val finalRes = lastResult!!
        assertEquals(MotionPhase.STOPPED, finalRes.phase)
        assertTrue("Gravity should be removed cleanly, got rms=${finalRes.rmsAccelMs2}", finalRes.rmsAccelMs2 < 0.05f)
        assertEquals(30, finalRes.targetVolumePercent)
    }

    @Test
    fun palletMoverMotionIncreasesVolumeAndStoppingDecreasesIt() {
        val engine = MotionVolumeEngine()
        var currentVol = 5 // idle (30% of 15 ~ 5)
        var tNs = 1_000_000_000L
        val stepNs = 40_000_000L

        // Phase 1: Start driving pallet mover (rolling vibration + acceleration ~2.2 m/s^2)
        var peakVol = currentVol
        var peakPhase = MotionPhase.STOPPED
        repeat(75) { i -> // 3 seconds of driving
            val vibe = (2.2 * sin(i * 1.1)).toFloat()
            val res = engine.processSample(
                x = vibe,
                y = 0.7f,
                z = (0.9 * sin(i * 1.7)).toFloat(),
                timestampNanos = tNs,
                includesGravity = false,
                settings = defaultSettings,
                maxStreamIndex = maxStreamIdx,
                currentStreamIndex = currentVol
            )
            if (res.shouldUpdateVolume) {
                currentVol = res.targetVolumeIndex
            }
            if (currentVol > peakVol) peakVol = currentVol
            peakPhase = res.phase
            tNs += stepNs
        }

        assertEquals(MotionPhase.MOVING, peakPhase)
        assertTrue("Expected volume to climb near max (12), got $peakVol", peakVol >= 11)

        // Phase 2: Come to a stop (5 seconds of stillness)
        var finalRes: MotionStepResult? = null
        repeat(150) { // 6 seconds stopped
            val res = engine.processSample(
                x = 0.01f,
                y = 0.01f,
                z = 0.0f,
                timestampNanos = tNs,
                includesGravity = false,
                settings = defaultSettings,
                maxStreamIndex = maxStreamIdx,
                currentStreamIndex = currentVol
            )
            if (res.shouldUpdateVolume) {
                currentVol = res.targetVolumeIndex
            }
            finalRes = res
            tNs += stepNs
        }

        assertEquals(MotionPhase.STOPPED, finalRes!!.phase)
        assertEquals("Expected volume to return to idle step (5), got $currentVol", 5, currentVol)
    }

    @Test
    fun higherSensitivityRespondsMoreStronglyToLightMotion() {
        val lowSensEngine = MotionVolumeEngine()
        val highSensEngine = MotionVolumeEngine()
        val lowSettings = defaultSettings.copy(sensitivity = 0.2f)
        val highSettings = defaultSettings.copy(sensitivity = 0.9f)

        var tNs = 1_000_000_000L
        val stepNs = 40_000_000L
        var lowLevel = 0f
        var highLevel = 0f

        repeat(40) { i ->
            val accel = (0.85 * sin(i * 0.9)).toFloat()
            lowLevel = lowSensEngine.processSample(
                accel, 0.2f, 0.2f, tNs, false, lowSettings, maxStreamIdx, 5
            ).smoothedLevel
            highLevel = highSensEngine.processSample(
                accel, 0.2f, 0.2f, tNs, false, highSettings, maxStreamIdx, 5
            ).smoothedLevel
            tNs += stepNs
        }

        assertTrue(
            "High sensitivity ($highLevel) should exceed low sensitivity ($lowLevel)",
            highLevel > lowLevel + 0.25f
        )
    }

    @Test
    fun singleShockSpikeDoesNotSlamVolumeImmediately() {
        val engine = MotionVolumeEngine()
        var currentVol = 5
        var tNs = 1_000_000_000L
        val stepNs = 40_000_000L

        // Establish idle
        repeat(10) {
            engine.processSample(0f, 0f, 0f, tNs, false, defaultSettings, maxStreamIdx, currentVol)
            tNs += stepNs
        }

        // Single huge drop/bump spike (40 m/s^2)
        val spikeRes = engine.processSample(
            40f, 30f, 20f, tNs, false, defaultSettings, maxStreamIdx, currentVol
        )
        if (spikeRes.shouldUpdateVolume) {
            currentVol = spikeRes.targetVolumeIndex
        }

        assertTrue(
            "Single spike should step smoothly (at most +1 step), got $currentVol",
            currentVol <= 6
        )
    }

    @Test
    fun audioBoostEngagesOnlyAfterHardwareMaxAndDropsToZeroWhenStopping() {
        val engine = MotionVolumeEngine()
        val boostSettings = defaultSettings.copy(
            minVolumePercent = 40,
            maxVolumePercent = 160,
            audioBoostEnabled = true
        )
        var currentVol = 6 // 40% of 15
        var currentBoostMb = 0
        var tNs = 1_000_000_000L
        val stepNs = 40_000_000L

        // Drive at full motion for 4 seconds
        var boostEngagedBeforeMaxHw = false
        repeat(100) { i ->
            val vibe = (2.5 * sin(i * 1.1)).toFloat()
            val res = engine.processSample(
                x = vibe,
                y = 0.8f,
                z = (1.0 * sin(i * 1.7)).toFloat(),
                timestampNanos = tNs,
                includesGravity = false,
                settings = boostSettings,
                maxStreamIndex = maxStreamIdx,
                currentStreamIndex = currentVol
            )
            if (res.shouldUpdateVolume) currentVol = res.targetVolumeIndex
            if (res.shouldUpdateBoost) currentBoostMb = res.targetBoostMb
            if (currentBoostMb > 0 && currentVol < maxStreamIdx) {
                boostEngagedBeforeMaxHw = true
            }
            tNs += stepNs
        }

        assertTrue("Boost must wait until hardware stream reaches 100%", !boostEngagedBeforeMaxHw)
        assertEquals("Hardware volume should reach max index 15", maxStreamIdx, currentVol)
        assertTrue("Expected boost near +600 mB, got $currentBoostMb", currentBoostMb >= 500)

        // Stop for 7 seconds -> boost drops cleanly back to 0 mB and volume returns to idle (6)
        repeat(175) {
            val res = engine.processSample(
                x = 0.0f,
                y = 0.0f,
                z = 0.0f,
                timestampNanos = tNs,
                includesGravity = false,
                settings = boostSettings,
                maxStreamIndex = maxStreamIdx,
                currentStreamIndex = currentVol
            )
            if (res.shouldUpdateVolume) currentVol = res.targetVolumeIndex
            if (res.shouldUpdateBoost) currentBoostMb = res.targetBoostMb
            tNs += stepNs
        }

        assertEquals("Boost should return cleanly to 0 mB when stopped", 0, currentBoostMb)
        assertEquals("Hardware volume should return to idle step (6)", 6, currentVol)
    }

    @Test
    fun disabledAudioBoostNeverOutputsPositiveGain() {
        val engine = MotionVolumeEngine()
        val nonBoostSettings = defaultSettings.copy(
            minVolumePercent = 40,
            maxVolumePercent = 180,
            audioBoostEnabled = false
        )
        var currentVol = maxStreamIdx
        var maxBoostSeen = 0
        var tNs = 1_000_000_000L

        repeat(60) { i ->
            val res = engine.processSample(
                x = (2.5 * sin(i * 1.1)).toFloat(),
                y = 0.9f,
                z = 0.7f,
                timestampNanos = tNs,
                includesGravity = false,
                settings = nonBoostSettings,
                maxStreamIndex = maxStreamIdx,
                currentStreamIndex = currentVol
            )
            if (res.targetBoostMb > maxBoostSeen) maxBoostSeen = res.targetBoostMb
            tNs += 40_000_000L
        }

        assertEquals(0, maxBoostSeen)
    }
}
