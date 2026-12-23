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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The light on the glass. With [follow] it stays where it is in the room while the phone turns, read
 * from the gravity sensor only while the Home is on screen. On GrapheneOS, without the Sensors
 * permission the sensor sends nothing and the light stays still.
 *
 * The sensor only says where the light belongs. The light goes there a little at every frame ([chase]), and
 * asks for frames only while it is on its way: with the phone held still nothing runs and nothing is drawn.
 */
@Composable
fun rememberLight(follow: Boolean): State<Offset> {
    val context = LocalContext.current
    // The Home asks for the light before it composes its first pane: the shaders get that long to be compiled,
    // on a thread of their own.
    Glazier.warm(context)
    val scope = rememberCoroutineScope()
    val turning = remember { Turning(scope) }
    LifecycleResumeEffect(follow) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val gravity = if (follow) sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) else null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) =
                turning.towards((event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f) * 1.2f)

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        // Fifty readings a second, where SENSOR_DELAY_UI gave fifteen: a light that moves at every frame needs
        // to hear of the phone more often than that. Android asks for a permission only above two hundred.
        if (gravity == null) turning.still() else sensors.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_GAME)
        onPauseOrDispose {
            sensors.unregisterListener(listener)
            turning.stop()
        }
    }
    return turning.light
}

/** The light as the glass reads it, and the frames that take it after the phone. */
private class Turning(private val scope: CoroutineScope) {
    val light = mutableStateOf(STILL_LIGHT)
    private val pursuit = Pursuit()
    private var frames: Job? = null

    /** The phone says the light belongs at [turn]. */
    fun towards(turn: Float) {
        if (!pursuit.told(turn) || frames?.isActive == true) return
        frames = scope.launch {
            var last = 0L
            val frame = { now: Long ->
                val shown = pursuit.shown
                val more = pursuit.frame(if (last == 0L) 0f else (now - last) / 1e9f)
                last = now
                if (pursuit.shown != shown) light.value = lightAt(pursuit.shown)
                more
            }
            while (withFrameNanos(frame)) {
                // Another frame: it is not there yet.
            }
        }
    }

    /** The Home is away: the light waits where it is, and sets off from there when the Home is back. */
    fun stop() {
        frames?.cancel()
        pursuit.halt()
    }

    /** A light that doesn't follow the phone. */
    fun still() {
        stop()
        pursuit.reset()
        light.value = STILL_LIGHT
    }
}
