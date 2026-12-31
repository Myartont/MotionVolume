package com.motionvolume.app.engine

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt

data class SpeedHistorySnapshot(
    val sessionPeakMs2: Float = 0f,
    val sessionPeakTimeMs: Long = 0L,
    val recentPeakMs2: Float = 0f,
    val relativeToPeakPercent: Int = 0,
    val recentOneSecBuckets: List<Float> = emptyList(),   // Up to 120 samples (last 2 minutes, 1/sec)
    val shiftBuckets: List<Float> = emptyList(),          // Up to 2400 samples (up to 10 hours, 15s/bucket)
    val shiftStartTimeMs: Long = 0L,
    val movingSeconds: Long = 0L,
    val totalSeconds: Long = 0L
)

/**
 * Pure-Kotlin, low-memory shift motion & relative top-speed tracker.
 *
 * Records:
 * - High-resolution 1-second buckets for the last 2 minutes (used for the live sparkline & 2m view)
 * - Compact 15-second buckets for up to 10 hours (~9.6 KB total RAM for a full warehouse shift)
 * - Sustained session peak (top speed reference) and rolling 15-minute peak
 * - Relative speed as a percentage (0..100%) of the recorded session top speed
 */
class MotionHistoryTracker {

    private val oneSecRing = ArrayDeque<Float>(MAX_ONE_SEC_BUCKETS + 1)
    private val shiftRing = ArrayDeque<Float>(MAX_SHIFT_BUCKETS + 1)

    private var shiftStartTimeMs: Long = 0L
    private var lastSecondBucketMs: Long = 0L
    private var lastShiftBucketMs: Long = 0L

    private var currentSecPeak: Float = 0f
    private var currentShiftPeak: Float = 0f
    private var sustainedRms: Float = 0f

    private var sessionPeakMs2: Float = 0f
    private var sessionPeakTimeMs: Long = 0L
    private var movingSeconds: Long = 0L
    private var totalSeconds: Long = 0L

    fun reset(nowWallMs: Long = 0L) {
        oneSecRing.clear()
        shiftRing.clear()
        shiftStartTimeMs = nowWallMs
        lastSecondBucketMs = nowWallMs
        lastShiftBucketMs = nowWallMs
        currentSecPeak = 0f
        currentShiftPeak = 0f
        sustainedRms = 0f
        sessionPeakMs2 = 0f
        sessionPeakTimeMs = 0L
        movingSeconds = 0L
        totalSeconds = 0L
    }

    /**
     * Records one filtered RMS acceleration reading.
     * Uses a short sustained EMA (~0.8s) when updating the session peak so a single
     * accidental phone bump or drop doesn't corrupt your top-speed reference.
     */
    fun recordSample(
        rmsAccelMs2: Float,
        isMoving: Boolean,
        nowWallMs: Long
    ) {
        val safeRms = rmsAccelMs2.coerceAtLeast(0f)

        if (shiftStartTimeMs == 0L) {
            shiftStartTimeMs = nowWallMs
            lastSecondBucketMs = nowWallMs
            lastShiftBucketMs = nowWallMs
        }

        // Smooth short sustained motion so a single 40ms knock doesn't set a fake top speed
        sustainedRms += SUSTAINED_ALPHA * (safeRms - sustainedRms)

        if (sustainedRms > sessionPeakMs2 && sustainedRms >= MIN_PEAK_THRESHOLD_MS2) {
            sessionPeakMs2 = sustainedRms
            sessionPeakTimeMs = nowWallMs
        }

        currentSecPeak = max(currentSecPeak, sustainedRms)
        currentShiftPeak = max(currentShiftPeak, sustainedRms)

        if (nowWallMs - lastSecondBucketMs >= ONE_SEC_MS) {
            oneSecRing.addLast(currentSecPeak)
            while (oneSecRing.size > MAX_ONE_SEC_BUCKETS) {
                oneSecRing.removeFirst()
            }
            totalSeconds++
            if (isMoving || currentSecPeak >= MOVING_RMS_THRESHOLD_MS2) {
                movingSeconds++
            }
            currentSecPeak = sustainedRms
            lastSecondBucketMs = nowWallMs
        }

        if (nowWallMs - lastShiftBucketMs >= SHIFT_BUCKET_MS) {
            shiftRing.addLast(currentShiftPeak)
            while (shiftRing.size > MAX_SHIFT_BUCKETS) {
                shiftRing.removeFirst()
            }
            currentShiftPeak = sustainedRms
            lastShiftBucketMs = nowWallMs
        }
    }

    fun snapshot(currentRmsMs2: Float): SpeedHistorySnapshot {
        val effectivePeak = max(sessionPeakMs2, currentSecPeak)
        val relativePct = if (effectivePeak >= MIN_PEAK_THRESHOLD_MS2) {
            ((currentRmsMs2.coerceAtLeast(0f) / effectivePeak) * 100f)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        // Rolling 15-minute peak (last 60 buckets of 15s + recent 1s ring)
        val recentShiftCount = 60
        var recentPeak = currentSecPeak
        if (shiftRing.isNotEmpty()) {
            val start = (shiftRing.size - recentShiftCount).coerceAtLeast(0)
            for (i in start until shiftRing.size) {
                if (shiftRing[i] > recentPeak) recentPeak = shiftRing[i]
            }
        }
        for (v in oneSecRing) {
            if (v > recentPeak) recentPeak = v
        }

        val oneSecList = ArrayList<Float>(oneSecRing.size + 1)
        oneSecList.addAll(oneSecRing)
        if (currentSecPeak > 0f || oneSecList.isNotEmpty()) {
            oneSecList.add(currentSecPeak)
        }

        val shiftList = ArrayList<Float>(shiftRing.size + 1)
        shiftList.addAll(shiftRing)
        if (currentShiftPeak > 0f || shiftList.isNotEmpty()) {
            shiftList.add(currentShiftPeak)
        }

        return SpeedHistorySnapshot(
            sessionPeakMs2 = sessionPeakMs2,
            sessionPeakTimeMs = sessionPeakTimeMs,
            recentPeakMs2 = recentPeak,
            relativeToPeakPercent = relativePct,
            recentOneSecBuckets = oneSecList,
            shiftBuckets = shiftList,
            shiftStartTimeMs = shiftStartTimeMs,
            movingSeconds = movingSeconds,
            totalSeconds = totalSeconds
        )
    }

    companion object {
        private const val ONE_SEC_MS = 1_000L
        private const val SHIFT_BUCKET_MS = 15_000L
        private const val MAX_ONE_SEC_BUCKETS = 120     // 2 minutes at 1 Hz
        private const val MAX_SHIFT_BUCKETS = 2_400     // 10 hours at 15s/bucket (~9.6 KB)
        private const val SUSTAINED_ALPHA = 0.08f       // ~0.5s sustained smoothing at 25 Hz
        private const val MIN_PEAK_THRESHOLD_MS2 = 0.30f
        private const val MOVING_RMS_THRESHOLD_MS2 = 0.35f

        /**
         * Computes the MotionVolumeEngine sensitivity value (0.05..1.0) whose full-scale
         * ceiling aligns with 90% of the user's recorded top speed.
         */
        fun sensitivityForPeak(peakMs2: Float): Float {
            val targetFullScale = (peakMs2 * 0.90f).coerceIn(0.90f, 5.50f)
            val ratio = targetFullScale / 5.50f
            val base = 0.90f / 5.50f
            val sens = (ln(ratio.toDouble()) / ln(base.toDouble())).toFloat()
            return sens.coerceIn(0.05f, 1.0f)
        }
    }
}
