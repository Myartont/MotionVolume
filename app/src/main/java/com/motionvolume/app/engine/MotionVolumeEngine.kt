package com.motionvolume.app.engine

import com.motionvolume.app.model.AppSettings
import com.motionvolume.app.model.MotionPhase
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Result of processing a single accelerometer sample.
 */
data class MotionStepResult(
    val rmsAccelMs2: Float,
    val instantLevel: Float,
    val smoothedLevel: Float,
    val targetVolumePercent: Int,
    val targetVolumeIndex: Int,
    val shouldUpdateVolume: Boolean,
    val phase: MotionPhase
)

/**
 * Pure-Kotlin motion-to-volume signal processor designed for noisy rolling equipment
 * (such as an electric pallet mover in a warehouse).
 *
 * Uses dynamic linear acceleration RMS (capturing both acceleration/braking and
 * continuous floor/motor rolling vibration without velocity integration drift),
 * paired with a dt-normalized asymmetric attack/hold/release envelope and step hysteresis.
 */
class MotionVolumeEngine {

    private var lastTimestampNanos: Long = 0L
    private var gravityInitialized: Boolean = false
    private var gravityX: Float = 0f
    private var gravityY: Float = 0f
    private var gravityZ: Float = 0f

    private var energySq: Float = 0f
    private var smoothedLevel: Float = 0f
    private var holdRemainingSec: Float = 0f

    private var lastAppliedIndex: Int? = null
    private var lastVolumeUpdateNanos: Long = 0L

    fun reset(initialVolumeIndex: Int? = null) {
        lastTimestampNanos = 0L
        gravityInitialized = false
        gravityX = 0f
        gravityY = 0f
        gravityZ = 0f
        energySq = 0f
        smoothedLevel = 0f
        holdRemainingSec = 0f
        lastAppliedIndex = initialVolumeIndex
        lastVolumeUpdateNanos = 0L
    }

    fun syncAppliedVolume(currentIndex: Int) {
        lastAppliedIndex = currentIndex
    }

    /**
     * Processes one sensor reading and returns updated motion metrics and whether the
     * system media volume should step to [MotionStepResult.targetVolumeIndex].
     *
     * @param x X-axis acceleration in m/s^2
     * @param y Y-axis acceleration in m/s^2
     * @param z Z-axis acceleration in m/s^2
     * @param timestampNanos Monotonic sensor timestamp in nanoseconds
     * @param includesGravity True if using raw TYPE_ACCELEROMETER, false for TYPE_LINEAR_ACCELERATION
     * @param settings Current user configuration
     * @param maxStreamIndex AudioManager.getStreamMaxVolume(STREAM_MUSIC)
     * @param currentStreamIndex Current actual STREAM_MUSIC volume index
     */
    fun processSample(
        x: Float,
        y: Float,
        z: Float,
        timestampNanos: Long,
        includesGravity: Boolean,
        settings: AppSettings,
        maxStreamIndex: Int,
        currentStreamIndex: Int
    ): MotionStepResult {
        val dt = computeDtSeconds(timestampNanos)

        // 1. Remove gravity if using raw accelerometer fallback
        val lx: Float
        val ly: Float
        val lz: Float
        if (includesGravity) {
            if (!gravityInitialized) {
                gravityX = x
                gravityY = y
                gravityZ = z
                gravityInitialized = true
                lx = 0f
                ly = 0f
                lz = 0f
            } else {
                val alphaG = exp(-dt / GRAVITY_TAU_SEC)
                gravityX = alphaG * gravityX + (1f - alphaG) * x
                gravityY = alphaG * gravityY + (1f - alphaG) * y
                gravityZ = alphaG * gravityZ + (1f - alphaG) * z
                lx = x - gravityX
                ly = y - gravityY
                lz = z - gravityZ
            }
        } else {
            lx = x
            ly = y
            lz = z
        }

        // 2. Compute spike-clamped linear acceleration magnitude & short-window RMS
        val rawMag = sqrt(lx * lx + ly * ly + lz * lz).coerceAtMost(MAX_CLAMPED_ACCEL_MS2)
        val alphaRms = 1f - exp(-dt / RMS_WINDOW_TAU_SEC)
        energySq += alphaRms * (rawMag * rawMag - energySq)
        val rmsAccel = sqrt(energySq.coerceAtLeast(0f))

        // 3. Map RMS acceleration into 0..1 instant level using sensitivity
        val sens = settings.sensitivity.coerceIn(0f, 1f)
        val noiseFloor = lerp(NOISE_FLOOR_LOW_SENS, NOISE_FLOOR_HIGH_SENS, sens)
        val fullScale = FULL_SCALE_LOW_SENS * (FULL_SCALE_HIGH_SENS / FULL_SCALE_LOW_SENS).pow(sens)

        val linearNorm = ((rmsAccel - noiseFloor) / (fullScale - noiseFloor)).coerceIn(0f, 1f)
        val instantLevel = if (linearNorm > 0f) linearNorm.pow(RESPONSE_CURVE_GAMMA) else 0f

        // 4. Asymmetric envelope follower: fast attack, brief hold, smooth release
        val resp = settings.responsiveness.coerceIn(0f, 1f)
        val attackSec = lerp(ATTACK_SMOOTH_SEC, ATTACK_SNAPPY_SEC, resp)
        val holdSec = lerp(HOLD_SMOOTH_SEC, HOLD_SNAPPY_SEC, resp)
        val releaseSec = lerp(RELEASE_SMOOTH_SEC, RELEASE_SNAPPY_SEC, resp)

        val prevSmoothed = smoothedLevel
        if (instantLevel >= smoothedLevel) {
            val alphaAttack = 1f - exp(-dt / attackSec)
            smoothedLevel += alphaAttack * (instantLevel - smoothedLevel)
            if (instantLevel > MOVING_THRESHOLD) {
                holdRemainingSec = holdSec
            }
        } else {
            if (holdRemainingSec > 0f) {
                holdRemainingSec = (holdRemainingSec - dt).coerceAtLeast(0f)
            } else {
                val alphaRelease = 1f - exp(-dt / releaseSec)
                smoothedLevel += alphaRelease * (instantLevel - smoothedLevel)
            }
        }

        if (smoothedLevel < IDLE_SNAP_EPSILON && instantLevel == 0f) {
            smoothedLevel = 0f
        }
        smoothedLevel = smoothedLevel.coerceIn(0f, 1f)

        // 5. Map smoothed motion envelope to target headphone volume
        val minPct = settings.safeMinPercent
        val maxPct = settings.safeMaxPercent
        val targetPercentFloat = minPct + smoothedLevel * (maxPct - minPct)
        val targetPercent = targetPercentFloat.roundToInt().coerceIn(0, 100)

        val safeMaxIdx = maxStreamIndex.coerceAtLeast(1)
        val targetFloatIndex = (targetPercentFloat / 100f) * safeMaxIdx
        val desiredIndex = targetFloatIndex.roundToInt().coerceIn(0, safeMaxIdx)

        // 6. Hysteresis + smooth stepping + rate limiting
        val referenceIndex = lastAppliedIndex ?: currentStreamIndex
        val elapsedSinceUpdateNs = timestampNanos - lastVolumeUpdateNanos
        val minIntervalNs = MIN_VOLUME_STEP_INTERVAL_MS * 1_000_000L

        var shouldUpdate = false
        var nextIndex = referenceIndex

        if (lastAppliedIndex == null) {
            // Initial alignment when service starts
            if (desiredIndex != currentStreamIndex) {
                nextIndex = desiredIndex
                shouldUpdate = true
                lastAppliedIndex = nextIndex
                lastVolumeUpdateNanos = timestampNanos
            } else {
                lastAppliedIndex = currentStreamIndex
            }
        } else if (elapsedSinceUpdateNs >= minIntervalNs || lastVolumeUpdateNanos == 0L) {
            val diffFromRef = targetFloatIndex - referenceIndex
            if (abs(diffFromRef) >= STEP_HYSTERESIS && desiredIndex != referenceIndex) {
                // Step by 1 toward target for silky-smooth volume transitions
                nextIndex = if (desiredIndex > referenceIndex) {
                    (referenceIndex + 1).coerceAtMost(desiredIndex)
                } else {
                    (referenceIndex - 1).coerceAtLeast(desiredIndex)
                }
                shouldUpdate = true
                lastAppliedIndex = nextIndex
                lastVolumeUpdateNanos = timestampNanos
            }
        }

        val phase = when {
            smoothedLevel < MOVING_THRESHOLD && instantLevel < MOVING_THRESHOLD -> MotionPhase.STOPPED
            instantLevel >= smoothedLevel - 0.03f || holdRemainingSec > 0f -> MotionPhase.MOVING
            smoothedLevel < prevSmoothed -> MotionPhase.SLOWING
            else -> MotionPhase.MOVING
        }

        return MotionStepResult(
            rmsAccelMs2 = rmsAccel,
            instantLevel = instantLevel,
            smoothedLevel = smoothedLevel,
            targetVolumePercent = targetPercent,
            targetVolumeIndex = nextIndex,
            shouldUpdateVolume = shouldUpdate,
            phase = phase
        )
    }

    private fun computeDtSeconds(timestampNanos: Long): Float {
        if (lastTimestampNanos == 0L) {
            lastTimestampNanos = timestampNanos
            return DEFAULT_DT_SEC
        }
        val rawDt = (timestampNanos - lastTimestampNanos) / 1_000_000_000f
        lastTimestampNanos = timestampNanos
        return rawDt.coerceIn(MIN_DT_SEC, MAX_DT_SEC)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    companion object {
        private const val DEFAULT_DT_SEC = 0.04f
        private const val MIN_DT_SEC = 0.004f
        private const val MAX_DT_SEC = 0.25f

        private const val GRAVITY_TAU_SEC = 0.25f
        private const val RMS_WINDOW_TAU_SEC = 0.25f
        private const val MAX_CLAMPED_ACCEL_MS2 = 12.0f

        private const val NOISE_FLOOR_LOW_SENS = 0.55f
        private const val NOISE_FLOOR_HIGH_SENS = 0.12f
        private const val FULL_SCALE_LOW_SENS = 5.50f
        private const val FULL_SCALE_HIGH_SENS = 0.90f
        private const val RESPONSE_CURVE_GAMMA = 0.85f

        private const val ATTACK_SMOOTH_SEC = 0.45f
        private const val ATTACK_SNAPPY_SEC = 0.15f
        private const val HOLD_SMOOTH_SEC = 1.60f
        private const val HOLD_SNAPPY_SEC = 0.25f
        private const val RELEASE_SMOOTH_SEC = 3.50f
        private const val RELEASE_SNAPPY_SEC = 0.65f

        private const val IDLE_SNAP_EPSILON = 0.01f
        private const val MOVING_THRESHOLD = 0.08f
        private const val STEP_HYSTERESIS = 0.65f
        private const val MIN_VOLUME_STEP_INTERVAL_MS = 140L
    }
}
