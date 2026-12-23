package io.github.sirionero.myglass.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The light on the glass. With [follow] it stays where it is in the room while the phone turns, read
 * from the gravity sensor only while the Home is on screen. On GrapheneOS, without the Sensors
 * permission the sensor sends nothing and the light stays still.
 */
@Composable
fun rememberLight(follow: Boolean): State<Offset> {
    val context = LocalContext.current
    val light = remember { mutableStateOf(STILL_LIGHT) }
    LifecycleResumeEffect(follow) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val gravity = if (follow) sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) else null
        var turn = 0f
        var shown = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                turn += ((event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f) * 1.2f - turn) * 0.18f
                // A phone lying still redraws nothing.
                if (abs(turn - shown) < 0.012f) return
                shown = turn
                light.value = Offset(
                    STILL_LIGHT.x * cos(turn) - STILL_LIGHT.y * sin(turn),
                    STILL_LIGHT.x * sin(turn) + STILL_LIGHT.y * cos(turn),
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (gravity == null) light.value = STILL_LIGHT else sensors.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { sensors.unregisterListener(listener) }
    }
    return light
}
