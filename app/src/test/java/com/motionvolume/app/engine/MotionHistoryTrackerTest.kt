package com.motionvolume.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionHistoryTrackerTest {

    @Test
    fun tracksRelativeTopSpeedAndBucketsOverTime() {
        val tracker = MotionHistoryTracker()
        var wallMs = 1_700_000_000_000L

        // Drive at ~2.5 m/s^2 for 20 seconds (25 Hz)
        repeat(500) {
            tracker.recordSample(rmsAccelMs2 = 2.5f, isMoving = true, nowWallMs = wallMs)
            wallMs += 40L
        }

        val peakSnap = tracker.snapshot(currentRmsMs2 = 1.25f)
        assertTrue("Expected session peak near 2.5, got ${peakSnap.sessionPeakMs2}", peakSnap.sessionPeakMs2 >= 2.4f)
        assertTrue("Expected ~50% relative speed at 1.25 m/s^2, got ${peakSnap.relativeToPeakPercent}", peakSnap.relativeToPeakPercent in 47..53)
        assertTrue("Expected >= 15 one-second buckets", peakSnap.recentOneSecBuckets.size >= 15)
        assertTrue("Expected >= 1 shift bucket", peakSnap.shiftBuckets.isNotEmpty())
        assertTrue("Expected >= 18 moving seconds", peakSnap.movingSeconds >= 18L)

        // Reset clears peak & history
        tracker.reset(wallMs)
        val afterReset = tracker.snapshot(0f)
        assertEquals(0f, afterReset.sessionPeakMs2, 0.001f)
        assertEquals(0, afterReset.relativeToPeakPercent)
        assertEquals(0L, afterReset.movingSeconds)
    }

    @Test
    fun singleBriefKnockDoesNotCreateFakeTopSpeed() {
        val tracker = MotionHistoryTracker()
        var wallMs = 1_700_000_000_000L

        // Idle for 2s
        repeat(50) {
            tracker.recordSample(0.05f, false, wallMs)
            wallMs += 40L
        }
        // Single 40ms knock of 8.0 m/s^2
        tracker.recordSample(8.0f, true, wallMs)
        wallMs += 40L

        val snap = tracker.snapshot(0.05f)
        assertTrue("Sustained peak should filter single knock well below 8.0, got ${snap.sessionPeakMs2}", snap.sessionPeakMs2 < 1.0f)
    }

    @Test
    fun sensitivityForPeakMapsHigherPeakToLowerSensitivity() {
        val lowPeakSens = MotionHistoryTracker.sensitivityForPeak(1.2f)
        val highPeakSens = MotionHistoryTracker.sensitivityForPeak(4.5f)
        assertTrue("Lower peak ($lowPeakSens) should need higher sensitivity than higher peak ($highPeakSens)", lowPeakSens > highPeakSens)
    }
}
