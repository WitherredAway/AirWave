package com.witherredaway.airwave.motion

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class AndroidMotionController(
    context: Context,
    private val tracker: SwingMotionTracker,
    private val onStateUpdated: (SwingState) -> Unit
) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
            ?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val gyroSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val linearAccelSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val accelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    var hapticsEnabled: Boolean = true
    private var isStarted: Boolean = false

    val hasGyroscope: Boolean get() = gyroSensor != null

    fun start() {
        if (isStarted) return
        tracker.reset()
        when {
            gyroSensor != null -> {
                sensorManager.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_FASTEST)
            }
            linearAccelSensor != null -> {
                sensorManager.registerListener(
                    this,
                    linearAccelSensor,
                    SensorManager.SENSOR_DELAY_FASTEST
                )
            }
            accelSensor != null -> {
                sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_FASTEST)
            }
        }
        isStarted = true
    }

    fun stop() {
        if (!isStarted) return
        sensorManager.unregisterListener(this)
        isStarted = false
    }

    fun triggerEdgeHaptic() {
        if (!hapticsEnabled) return
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        } else {
            VibrationEffect.createOneShot(16L, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        vib.vibrate(effect)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val state = when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                tracker.onGyroSample(
                    gyroY = event.values[1],
                    gyroZ = event.values[2],
                    timestampNs = event.timestamp
                )
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                tracker.onAccelSample(
                    accelX = event.values[0],
                    timestampNs = event.timestamp,
                    includesGravity = false
                )
            }
            Sensor.TYPE_ACCELEROMETER -> {
                tracker.onAccelSample(
                    accelX = event.values[0],
                    timestampNs = event.timestamp,
                    includesGravity = true
                )
            }
            else -> return
        }
        if (state.edgeTriggered != null) {
            triggerEdgeHaptic()
        }
        onStateUpdated(state)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
