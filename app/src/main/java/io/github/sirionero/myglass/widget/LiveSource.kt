package io.github.sirionero.myglass.widget

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Reads the phone while the Home is on screen: once a minute, or once a second if a widget shows them. */
@Composable
fun rememberLive(seconds: Boolean): State<Live> {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val owner = LocalLifecycleOwner.current
    val live = remember { mutableStateOf(read(context, Live(ZonedDateTime.now(), locale = locale))) }
    LaunchedEffect(owner, seconds, locale) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val changes = object : BroadcastReceiver() {
                override fun onReceive(from: Context, intent: Intent) {
                    live.value = if (intent.action == Intent.ACTION_BATTERY_CHANGED) live.value.withBattery(intent) else read(context, live.value)
                }
            }
            val torch = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == Torch.camera(context)) live.value = live.value.copy(torch = enabled)
                }
            }
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            }
            context.registerReceiver(changes, filter, Context.RECEIVER_NOT_EXPORTED)
            val cameras = context.getSystemService(CameraManager::class.java)
            runCatching { cameras?.registerTorchCallback(torch, null) }
            try {
                while (true) {
                    live.value = read(context, live.value.copy(locale = locale))
                    val beat = if (seconds) 1_000L else 60_000L
                    delay(beat - System.currentTimeMillis() % beat + 5)
                }
            } finally {
                context.unregisterReceiver(changes)
                runCatching { cameras?.unregisterTorchCallback(torch) }
            }
        }
    }
    return live
}

private fun read(context: Context, last: Live): Live {
    val zone = ZoneId.systemDefault()
    val alarm = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime
    val disk = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    return last.copy(
        now = ZonedDateTime.now(zone),
        alarm = alarm?.let { Instant.ofEpochMilli(it).atZone(zone) },
        storage = disk?.let { 1f - it.availableBytes / it.totalBytes.coerceAtLeast(1).toFloat() } ?: 0f,
        hours24 = DateFormat.is24HourFormat(context),
    )
}

private fun Live.withBattery(intent: Intent): Live {
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, battery)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    return copy(battery = level * 100 / scale, charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
}

/** The torch, which Android lets any app switch without the camera permission. */
object Torch {
    private var known: String? = null

    fun camera(context: Context): String? = known ?: runCatching {
        val cameras = context.getSystemService(CameraManager::class.java)
        cameras.cameraIdList.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
    }.getOrNull()?.also { known = it }

    fun set(context: Context, on: Boolean) {
        val camera = camera(context) ?: return
        runCatching { context.getSystemService(CameraManager::class.java).setTorchMode(camera, on) }
    }
}
