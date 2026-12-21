package com.witherredaway.airwave

import com.witherredaway.airwave.motion.SwingDirection
import com.witherredaway.airwave.motion.SwingEdge
import com.witherredaway.airwave.motion.SwingMotionTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SwingMotionTrackerTest {

    @Test
    fun gyroSwingAdvancesAndReversesPhaseSpatially() {
        val tracker = SwingMotionTracker(sensitivity = 1.0f, mirrorMode = false)
        val dtNs = 10_000_000L // 10ms (100Hz)
        var t = 1_000_000_000L

        // Sweep right (negative gyroZ -> positive angular velocity)
        var maxPhase = 0f
        var sawLeftToRight = false
        for (i in 0 until 35) {
            t += dtNs
            val state = tracker.onGyroSample(gyroY = 0f, gyroZ = -3.0f, timestampNs = t)
            if (state.phase > maxPhase) maxPhase = state.phase
            if (state.direction == SwingDirection.LEFT_TO_RIGHT) sawLeftToRight = true
        }
        assertTrue("Expected phase to approach right edge, was $maxPhase", maxPhase > 0.85f)
        assertTrue("Expected LEFT_TO_RIGHT direction during forward sweep", sawLeftToRight)

        // Reverse sweep left (positive gyroZ -> negative angular velocity)
        var minPhase = 1f
        var sawRightToLeft = false
        for (i in 0 until 70) {
            t += dtNs
            val state = tracker.onGyroSample(gyroY = 0f, gyroZ = 3.0f, timestampNs = t)
            if (state.phase < minPhase) minPhase = state.phase
            if (state.direction == SwingDirection.RIGHT_TO_LEFT) sawRightToLeft = true
        }
        assertTrue("Expected phase to return toward left edge, was $minPhase", minPhase < 0.2f)
        assertTrue("Expected RIGHT_TO_LEFT direction during return sweep", sawRightToLeft)
    }

    @Test
    fun mirrorModeInvertsPhase() {
        val normal = SwingMotionTracker(mirrorMode = false)
        val mirrored = SwingMotionTracker(mirrorMode = true)
        val dtNs = 10_000_000L
        var t = 1_000_000_000L

        var normalPhase = 0.5f
        var mirroredPhase = 0.5f
        for (i in 0 until 20) {
            t += dtNs
            normalPhase = normal.onGyroSample(0f, -2.5f, t).phase
            mirroredPhase = mirrored.onGyroSample(0f, -2.5f, t).phase
        }
        assertEquals(1f - normalPhase, mirroredPhase, 0.001f)
    }

    @Test
    fun autoPaceTriggersBothEdgesWithDebounce() {
        val tracker = SwingMotionTracker()
        val edges = mutableListOf<SwingEdge>()
        var t = 1_000_000_000L
        // Sample 2 seconds at 100Hz with 1Hz frequency -> should hit both LEFT and RIGHT edges
        for (i in 0 until 200) {
            val state = tracker.sampleAutoPace(timestampNs = t, frequencyHz = 1.0f)
            state.edgeTriggered?.let { edges.add(it) }
            t += 10_000_000L
        }
        assertTrue("Expected LEFT edge trigger", edges.contains(SwingEdge.LEFT))
        assertTrue("Expected RIGHT edge trigger", edges.contains(SwingEdge.RIGHT))
        // Consecutive edges must alternate (never duplicate same side)
        for (i in 1 until edges.size) {
            assertTrue("Edges should alternate", edges[i] != edges[i - 1])
        }
    }

    @Test
    fun accelerometerFallbackTracksOscillation() {
        val tracker = SwingMotionTracker()
        var t = 1_000_000_000L
        val phases = mutableListOf<Float>()
        for (i in 0 until 150) {
            val sec = i * 0.01
            val accelX = (8.0 * sin(2.0 * PI * 1.5 * sec)).toFloat()
            val state = tracker.onAccelSample(accelX, t, includesGravity = false)
            phases.add(state.phase)
            t += 10_000_000L
        }
        val minP = phases.minOrNull()
        val maxP = phases.maxOrNull()
        assertNotNull(minP)
        assertNotNull(maxP)
        assertTrue("Expected meaningful oscillation range, got $minP..$maxP", (maxP!! - minP!!) > 0.4f)
    }

    @Test
    fun horizontalYawSweepTracksPositiveGyroYAndCalibratesOnReversal() {
        val tracker = SwingMotionTracker()
        var t = 1_000_000_000L
        val dtNs = 10_000_000L

        // Sweep right via yaw (+gyroY)
        var peakRight = 0f
        for (i in 0 until 30) {
            t += dtNs
            val state = tracker.onGyroSample(gyroY = 2.5f, gyroZ = 0f, timestampNs = t)
            if (state.phase > peakRight) peakRight = state.phase
        }
        assertTrue("Expected positive gyroY to sweep toward right edge, got $peakRight", peakRight > 0.85f)

        // Sweep back left (-gyroY) -> reversal should recalibrate cleanly
        var peakLeft = 1f
        for (i in 0 until 60) {
            t += dtNs
            val state = tracker.onGyroSample(gyroY = -2.5f, gyroZ = 0f, timestampNs = t)
            if (state.phase < peakLeft) peakLeft = state.phase
        }
        assertTrue("Expected negative gyroY to sweep back toward left edge, got $peakLeft", peakLeft < 0.15f)
    }
}
