package com.makd.afinity.player.audiobookshelf

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

private const val SHAKE_G_FORCE = 2.0f
private const val SHAKE_MOVES = 3
private const val SHAKE_WINDOW_MS = 600L
private const val SHAKE_COOLDOWN_MS = 2_000L

internal class ShakeDetector(context: Context, private val onShake: () -> Unit) :
    SensorEventListener {
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val strongMoves = ArrayDeque<Long>()
    private var listening = false
    private var lastShakeAt = 0L

    fun setListening(enabled: Boolean) {
        if (enabled == listening) return
        val manager = sensorManager ?: return
        val sensor = accelerometer ?: return
        strongMoves.clear()
        listening =
            if (enabled) {
                manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            } else {
                manager.unregisterListener(this)
                false
            }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (gForce < SHAKE_G_FORCE) return
        val now = SystemClock.elapsedRealtime()
        strongMoves.addLast(now)
        while (strongMoves.isNotEmpty() && now - strongMoves.first() > SHAKE_WINDOW_MS) {
            strongMoves.removeFirst()
        }
        if (strongMoves.size < SHAKE_MOVES || now - lastShakeAt < SHAKE_COOLDOWN_MS) return
        lastShakeAt = now
        strongMoves.clear()
        onShake()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
