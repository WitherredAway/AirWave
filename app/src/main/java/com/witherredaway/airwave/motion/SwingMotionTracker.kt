package com.witherredaway.airwave.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

enum class SwingEdge {
    LEFT,
    RIGHT
}

enum class SwingDirection {
    LEFT_TO_RIGHT,
    RIGHT_TO_LEFT,
    IDLE
}

data class SwingState(
    val phase: Float,
    val direction: SwingDirection,
    val isActive: Boolean,
    val edgeTriggered: SwingEdge? = null
)

/**
 * Reversal-calibrated sensor-fusion tracker that locks a virtual banner to physical
 * mid-air space during back-and-forth arm waves.
 *
 * Instead of aggressively decaying angle mid-sweep (which causes drift during slower
 * waves), this tracks each left/right turnaround point and dynamically centers the
 * arc between them, matching the user's natural arm swing width automatically.
 */
class SwingMotionTracker(
    var sensitivity: Float = 1.0f,
    var mirrorMode: Boolean = false
) {
    private var angleRad: Float = 0f
    private var filteredVelocity: Float = 0f
    private var lastGyroTimestampNs: Long = 0L

    // Reversal-calibrated arc bounds (eliminates gyro drift without mid-sweep sag)
    private var centerAngle: Float = 0f
    private var halfSpan: Float = DEFAULT_HALF_SPAN_RAD
    private var currentSweepMin: Float = 0f
    private var currentSweepMax: Float = 0f
    private var lastSign: Int = 0
    private var idleSeconds: Float = 0f

    // Dominant axis energy tracking (handles both windshield-wiper Z and horizontal yaw Y)
    private var energyY: Float = 0f
    private var energyZ: Float = 0f

    // Accelerometer fallback state
    private var accelVelocity: Float = 0f
    private var accelPosition: Float = 0f
    private var accelPeak: Float = DEFAULT_ACCEL_PEAK
    private var lastAccelTimestampNs: Long = 0L
    private var gravityX: Float = 0f

    // Edge haptic debounce
    private var lastEdge: SwingEdge? = null
    private var lastEdgeTimeNs: Long = 0L

    // Auto-pace state
    private var autoPaceStartNs: Long = 0L

    fun reset() {
        angleRad = 0f
        filteredVelocity = 0f
        lastGyroTimestampNs = 0L
        centerAngle = 0f
        halfSpan = DEFAULT_HALF_SPAN_RAD
        currentSweepMin = 0f
        currentSweepMax = 0f
        lastSign = 0
        idleSeconds = 0f
        energyY = 0f
        energyZ = 0f
        accelVelocity = 0f
        accelPosition = 0f
        accelPeak = DEFAULT_ACCEL_PEAK
        lastAccelTimestampNs = 0L
        gravityX = 0f
        lastEdge = null
        lastEdgeTimeNs = 0L
        autoPaceStartNs = 0L
    }

    /**
     * Feed a gyroscope sample (rad/s in Android device coordinates).
     * Held upright facing the viewer:
     * - Windshield-wiper forearm wave rotates around Z (-gyroZ > 0 moves toward viewer's right)
     * - Horizontal torso sweep rotates around Y (+gyroY > 0 moves toward viewer's right)
     */
    fun onGyroSample(gyroY: Float, gyroZ: Float, timestampNs: Long): SwingState {
        if (lastGyroTimestampNs == 0L) {
            lastGyroTimestampNs = timestampNs
            return SwingState(
                phase = applyMirror(0.5f),
                direction = SwingDirection.IDLE,
                isActive = false
            )
        }

        val dt = ((timestampNs - lastGyroTimestampNs) * 1e-9f).coerceIn(0f, MAX_DT_SEC)
        lastGyroTimestampNs = timestampNs
        if (dt <= 0f) {
            return currentGyroState(timestampNs)
        }

        val decay = (1f - dt * 1.5f).coerceIn(0.5f, 0.99f)
        energyY = energyY * decay + abs(gyroY) * dt
        energyZ = energyZ * decay + abs(gyroZ) * dt

        val rawOmega = if (energyZ >= energyY * 0.85f) -gyroZ else gyroY
        filteredVelocity = filteredVelocity * 0.30f + rawOmega * 0.70f

        val isMoving = abs(filteredVelocity) > ACTIVE_OMEGA_THRESHOLD
        if (isMoving) {
            idleSeconds = 0f
            angleRad += filteredVelocity * dt
            if (angleRad < currentSweepMin) currentSweepMin = angleRad
            if (angleRad > currentSweepMax) currentSweepMax = angleRad

            val sign = if (filteredVelocity > 0f) 1 else -1
            if (lastSign != 0 && sign != lastSign) {
                // Reversal detected: update arc center and half-span from completed stroke
                val observedSpan = (currentSweepMax - currentSweepMin) * 0.5f
                if (observedSpan >= MIN_CALIBRATION_SPAN_RAD) {
                    val observedCenter = (currentSweepMax + currentSweepMin) * 0.5f
                    centerAngle = centerAngle * 0.45f + observedCenter * 0.55f
                    halfSpan = (halfSpan * 0.5f + observedSpan * 0.5f)
                        .coerceIn(MIN_HALF_SPAN_RAD, MAX_HALF_SPAN_RAD)
                }
                currentSweepMin = angleRad
                currentSweepMax = angleRad
            }
            lastSign = sign
        } else {
            idleSeconds += dt
            // Only recenter gently when the user has stopped waving
            if (idleSeconds > 0.35f) {
                val leak = (1f - dt * 2.0f).coerceIn(0.7f, 1f)
                angleRad = centerAngle + (angleRad - centerAngle) * leak
            }
        }

        return currentGyroState(timestampNs)
    }

    /**
     * Fallback for devices without a gyroscope: uses linear acceleration along X
     * (or raw accelerometer X if [includesGravity] is true).
     */
    fun onAccelSample(
        accelX: Float,
        timestampNs: Long,
        includesGravity: Boolean = false
    ): SwingState {
        if (lastAccelTimestampNs == 0L) {
            lastAccelTimestampNs = timestampNs
            if (includesGravity) gravityX = accelX
            return SwingState(
                phase = applyMirror(0.5f),
                direction = SwingDirection.IDLE,
                isActive = false
            )
        }

        val dt = ((timestampNs - lastAccelTimestampNs) * 1e-9f).coerceIn(0f, MAX_DT_SEC)
        lastAccelTimestampNs = timestampNs
        if (dt <= 0f) {
            return currentAccelState(timestampNs)
        }

        val linearX = if (includesGravity) {
            gravityX = gravityX * 0.85f + accelX * 0.15f
            accelX - gravityX
        } else {
            accelX
        }

        accelVelocity = accelVelocity * (1f - dt * 2.0f).coerceIn(0.7f, 1f) + linearX * dt
        accelPosition = accelPosition * (1f - dt * 2.0f).coerceIn(0.7f, 1f) + accelVelocity * dt

        val absPos = abs(accelPosition)
        if (absPos > accelPeak) {
            accelPeak = accelPeak * 0.6f + absPos * 0.4f
        } else {
            val minPeak = DEFAULT_ACCEL_PEAK / sensitivity.coerceIn(0.4f, 2.5f)
            accelPeak = max(minPeak, accelPeak * (1f - dt * 0.25f))
        }

        return currentAccelState(timestampNs)
    }

    /**
     * Metronome / auto-pace wave generator for previewing or rhythm-guided waving.
     */
    fun sampleAutoPace(timestampNs: Long, frequencyHz: Float): SwingState {
        if (autoPaceStartNs == 0L) {
            autoPaceStartNs = timestampNs
        }
        val elapsedSec = ((timestampNs - autoPaceStartNs) * 1e-9).coerceAtLeast(0.0)
        val freq = frequencyHz.coerceIn(0.3f, 4.0f).toDouble()
        val omegaT = 2.0 * PI * freq * elapsedSec
        val rawPhase = (0.5 - 0.5 * cos(omegaT)).toFloat().coerceIn(0f, 1f)
        val slope = sin(omegaT).toFloat()
        val direction = when {
            slope > 0.05f -> SwingDirection.LEFT_TO_RIGHT
            slope < -0.05f -> SwingDirection.RIGHT_TO_LEFT
            else -> SwingDirection.IDLE
        }
        val edge = detectEdge(rawPhase, timestampNs, isActive = true)
        return SwingState(
            phase = applyMirror(rawPhase),
            direction = direction,
            isActive = true,
            edgeTriggered = edge
        )
    }

    private fun currentGyroState(timestampNs: Long): SwingState {
        val effectiveHalfSpan = (halfSpan / sensitivity.coerceIn(0.4f, 2.5f))
            .coerceAtLeast(0.14f)
        val relativeAngle = angleRad - centerAngle
        val normalized = (relativeAngle / effectiveHalfSpan).coerceIn(-1f, 1f)
        val rawPhase = (normalized + 1f) * 0.5f
        val isActive = idleSeconds < 0.25f &&
            (abs(filteredVelocity) > ACTIVE_OMEGA_THRESHOLD || abs(relativeAngle) > 0.08f)
        val direction = when {
            filteredVelocity > ACTIVE_OMEGA_THRESHOLD -> SwingDirection.LEFT_TO_RIGHT
            filteredVelocity < -ACTIVE_OMEGA_THRESHOLD -> SwingDirection.RIGHT_TO_LEFT
            else -> SwingDirection.IDLE
        }
        val edge = detectEdge(rawPhase, timestampNs, isActive)
        return SwingState(
            phase = applyMirror(rawPhase),
            direction = direction,
            isActive = isActive,
            edgeTriggered = edge
        )
    }

    private fun currentAccelState(timestampNs: Long): SwingState {
        val effectivePeak = (accelPeak / sensitivity.coerceIn(0.4f, 2.5f))
            .coerceAtLeast(0.04f)
        val normalized = (accelPosition / effectivePeak).coerceIn(-1f, 1f)
        val rawPhase = (normalized + 1f) * 0.5f
        val isActive = abs(accelVelocity) > 0.15f || abs(accelPosition) > 0.03f
        val direction = when {
            accelVelocity > 0.15f -> SwingDirection.LEFT_TO_RIGHT
            accelVelocity < -0.15f -> SwingDirection.RIGHT_TO_LEFT
            else -> SwingDirection.IDLE
        }
        val edge = detectEdge(rawPhase, timestampNs, isActive)
        return SwingState(
            phase = applyMirror(rawPhase),
            direction = direction,
            isActive = isActive,
            edgeTriggered = edge
        )
    }

    private fun detectEdge(rawPhase: Float, timestampNs: Long, isActive: Boolean): SwingEdge? {
        if (!isActive) return null
        val candidate = when {
            rawPhase <= EDGE_THRESHOLD -> SwingEdge.LEFT
            rawPhase >= 1f - EDGE_THRESHOLD -> SwingEdge.RIGHT
            else -> return null
        }
        val enoughTimePassed = (timestampNs - lastEdgeTimeNs) >= EDGE_DEBOUNCE_NS
        return if (candidate != lastEdge && enoughTimePassed) {
            lastEdge = candidate
            lastEdgeTimeNs = timestampNs
            candidate
        } else {
            null
        }
    }

    private fun applyMirror(rawPhase: Float): Float =
        if (mirrorMode) (1f - rawPhase).coerceIn(0f, 1f) else rawPhase.coerceIn(0f, 1f)

    companion object {
        private const val MAX_DT_SEC = 0.1f
        private const val DEFAULT_HALF_SPAN_RAD = 0.45f
        private const val MIN_HALF_SPAN_RAD = 0.25f
        private const val MAX_HALF_SPAN_RAD = 1.40f
        private const val MIN_CALIBRATION_SPAN_RAD = 0.15f
        private const val ACTIVE_OMEGA_THRESHOLD = 0.35f
        private const val DEFAULT_ACCEL_PEAK = 0.18f
        private const val EDGE_THRESHOLD = 0.07f
        private const val EDGE_DEBOUNCE_NS = 140_000_000L
    }
}
