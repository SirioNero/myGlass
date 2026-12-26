package it.plancia.ha

import android.app.Application
import it.plancia.ha.door.FakeHome
import it.plancia.ha.door.FakePhone
import it.plancia.ha.door.House
import it.plancia.ha.door.Phone
import it.plancia.ha.door.Shelf
import java.util.Locale
import kotlin.concurrent.thread

/** Trial: where the true door of Plancia looks for its house. Behind it is the Home Assistant that Plancia's own tests pretend. */
class PlanciaApp : Application() {
    private val home = FakeHome().apply {
        area("v", "Veranda")
        area("s", "Soppalco")
        area("g", "Giardino")
        area("c", "Cantina")
        add("light.veranda", "Luce veranda", "off", area = "v")
        add("light.soppalco", "Luce soppalco", "on", area = "s")
        add("light.cantina", "Luce cantina", "unavailable", area = "c")
        add("light.bacheca", "Faretto bacheca", "off", area = "s")
        add("switch.acquario", "Presa acquario", "on", area = "s")
        add("cover.vialetto", "Cancello vialetto", "closed", deviceClass = "gate", area = "g")
        add("cover.rimessa", "Basculante rimessa", "closed", deviceClass = "garage", area = "g")
        add("lock.portone", "Serratura portone", "locked", area = "g")
        add("sensor.veranda", "Temperatura veranda", "21.5", area = "v", attributes = mapOf("unit_of_measurement" to "°C"))
        add("cover.veranda", "Tapparella veranda", "closed", deviceClass = "shutter", area = "v")
        add("vacuum.zenzero", "Robot Zenzero", "paused", area = "s")
        add("alarm_control_panel.perimetro", "Allarme perimetro", "armed_night")
        add("scene.cinema", "Serata cinema", FakeHome.EARLIER)
        // What Plancia says of these only with the lines that it is to have.
        add("lock.cantina", "Serratura cantina", "jammed", area = "c")
        add("vacuum.menta", "Robot Menta", "error", area = "c")
        // One lamp takes what it is told, and nobody sees it change; and the blind goes on opening until it is stopped.
        val does = service
        service = { one, what ->
            when {
                one.id == "light.bacheca" -> emptyList()
                what == "open_cover" -> listOf(one.copy(state = "opening"))
                else -> does(one, what)
            }
        }
    }

    /** The phone of Plancia's tests, with the time that it is. */
    private class Today(private val phone: Phone) : Phone by phone {
        override fun time() = System.currentTimeMillis()
    }

    val house by lazy { House(Today(FakePhone().apply { homes[FakePhone.HOME] = home }), Shelf(cacheDir, noBackupFilesDir)) }

    override fun onCreate() {
        super.onCreate()
        // It gets warmer all the time.
        thread(isDaemon = true) {
            while (true) {
                Thread.sleep(20_000)
                home.states.computeIfPresent("sensor.veranda") { _, now -> now.copy(state = String.format(Locale.ROOT, "%.1f", now.state.toDouble() + 0.5)) }
            }
        }
    }
}

object R {
    object array {
        val myglass_allowlist = io.github.sirionero.myglass.friend.R.array.myglass_allowlist
    }
}
