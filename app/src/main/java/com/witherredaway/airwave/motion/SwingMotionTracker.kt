package com.witherredaway.airwave.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max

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
 * Sensor-fusion tracker that maps back-and-forth arm waving to a spatially locked
 * phase in [0f, 1f].
 *
 * When sweeping left->right, phase moves 0->1. On the return sweep right->left,
 * phase moves 1->0 so characters remain spatially anchored in mid-air rather than
 * mirroring backwards.
 */
class SwingMotionTracker(
    var sensitivity: Float = 1.0f,
    var mirrorMode: Boolean = false
) {
    private var angleRad: Float = 0f
    private var peakAmplitude: Float = DEFAULT_AMPLITUDE_RAD
    private var filteredVelocity: Float = 0f
    private var lastGyroTimestampNs: Long = 0L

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
        peakAmplitude = DEFAULT_AMPLITUDE_RAD
        filteredVelocity = 0f
        lastGyroTimestampNs = 0L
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
     * Z = roll (windshield-wiper forearm wave), Y = yaw (horizontal sweep).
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

        // Smoothly track whether user is waving via windshield-wiper (Z) or horizontal sweep (Y)
        val decay = (1f - dt * 1.5f).coerceIn(0.5f, 0.99f)
        energyY = energyY * decay + abs(gyroY) * dt
        energyZ = energyZ * decay + abs(gyroZ) * dt

        // Negate Z so waving right with screen facing viewer produces positive velocity
        val rawOmega = if (energyZ >= energyY * 0.85f) -gyroZ else -gyroY
        filteredVelocity = filteredVelocity * 0.35f + rawOmega * 0.65f

        // Integrate angular velocity with gentle high-pass recentering to eliminate gyro drift
        val recenterDecay = (1f - dt * DRIFT_RECENTER_RATE).coerceIn(0.8f, 1f)
        angleRad = angleRad * recenterDecay + filteredVelocity * dt

        // Adaptively track the user's swing amplitude
        val absAngle = abs(angleRad)
        if (absAngle > peakAmplitude) {
            peakAmplitude = peakAmplitude * 0.6f + absAngle * 0.4f
        } else {
            val minAmp = (MIN_AMPLITUDE_RAD / sensitivity.coerceIn(0.4f, 2.5f))
            peakAmplitude = max(minAmp, peakAmplitude * (1f - dt * AMPLITUDE_DECAY_RATE))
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

        // Double integration with aggressive high-pass damping to prevent drift
        accelVelocity = accelVelocity * (1f - dt * 2.2f).coerceIn(0.7f, 1f) + linearX * dt
        accelPosition = accelPosition * (1f - dt * 2.2f).coerceIn(0.7f, 1f) + accelVelocity * dt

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
        val slope = kotlin.math.sin(omegaT).toFloat()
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
        val effectiveAmp = (peakAmplitude / sensitivity.coerceIn(0.4f, 2.5f))
            .coerceAtLeast(0.15f)
        val normalized = (angleRad / effectiveAmp).coerceIn(-1f, 1f)
        val rawPhase = (normalized + 1f) * 0.5f
        val isActive = abs(filteredVelocity) > ACTIVE_OMEGA_THRESHOLD ||
            abs(angleRad) > ACTIVE_ANGLE_THRESHOLD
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
        private const val DEFAULT_AMPLITUDE_RAD = 0.55f
        private const val MIN_AMPLITUDE_RAD = 0.30f
        private const val DRIFT_RECENTER_RATE = 0.9f
        private const val AMPLITUDE_DECAY_RATE = 0.22f
        private const val ACTIVE_OMEGA_THRESHOLD = 0.45f
        private const val ACTIVE_ANGLE_THRESHOLD = 0.08f
        private const val DEFAULT_ACCEL_PEAK = 0.18f
        private const val EDGE_THRESHOLD = 0.08f
        private const val EDGE_DEBOUNCE_NS = 140_000_000L
    }
}
