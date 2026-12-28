package io.github.sirionero.myglass.search

import android.content.ContentProviderClient
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

/** What the door of myCar is found by: not the action of a source, as a myGlass of before would take myCar for a house. */
internal const val MEDIA = "io.github.sirionero.myglass.MEDIA"

/**
 * How long hello and allow may take: the door answers them at once, without the network, but the process of myCar may have to
 * start first, cold: with Android 17 up to 4.6 s in the emulator, and more on a phone just turned on. Then it is as if it said
 * nothing, and it is asked again the next time.
 */
private const val DOOR_TIME = 8_000L

/** No icon of a service is read that is larger than this: one is a small PNG. */
private const val ICON_BYTES = 256 shl 10

/**
 * The door of myCar, as the pact with it says (the pact of myCar and the search): who [app] is, signed as it is, at the
 * [authority] that Android gives for it. Only hello and allow, what the card asks; never anything that goes over the network.
 * A call to another app can't be taken back and may never end: it holds the thread of the door, and nothing else of myGlass,
 * and after [DOOR_TIME] who asked hears nothing. What goes wrong is only its kind in the log.
 */
internal class KinDoor(private val context: Context, private val app: Signed, val authority: String) {
    private val thread = Executors.newSingleThreadExecutor { Thread(it, "myGlass door of myCar").apply { isDaemon = true } }

    /** What myCar says of itself and of its services; null where it said nothing, or nothing that the pact has. */
    suspend fun hello(): CarHello? = ask { door ->
        val said = door.call("hello", null, Bundle().apply { putInt("version", CAR_PACT) }) ?: return@ask null
        val state = carState(said.getString("state")) ?: return@ask null
        val services = said.getParcelableArrayList("services", Bundle::class.java).orEmpty().take(40).mapNotNull {
            carService(it.getString("id"), it.getString("name"), it.getString("kind"), it.getString("icon"), authority)
        }
        CarHello(said.getInt("version", 0), state, services.distinctBy { it.id })
    }

    /** Says the yes of the card, or takes it back: what myCar keeps after that; null where it said nothing. */
    suspend fun allow(on: Boolean): CarState? = ask { door -> carState(door.call("allow", null, Bundle().apply { putBoolean("on", on) })?.getString("state")) }

    /** The icon of [service], as small as [side] pixels; null where there is none yet, as the pact says can be. */
    suspend fun icon(service: CarService, side: Int): android.graphics.Bitmap? = ask { door ->
        val address = Uri.parse(service.icon ?: return@ask null)
        // Of any type that myCar says, or none: what it is, the decoder sees.
        val bytes = door.openTypedAssetFile(address, "*/*", null, null)?.use { file ->
            file.createInputStream().use { it.readNBytes(ICON_BYTES + 1) }
        } ?: return@ask null
        if (bytes.size > ICON_BYTES) return@ask null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@ask null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= side && bounds.outHeight / (sample * 2) >= side) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.let { android.graphics.Bitmap.createScaledBitmap(it, side, side, true).also { small -> if (small !== it) it.recycle() } }
    }

    private suspend fun <T> ask(what: (ContentProviderClient) -> T?): T? {
        val answer = CompletableDeferred<T?>()
        thread.execute {
            answer.complete(
                try {
                    if (!still()) {
                        null
                    } else {
                        // An unstable one: if the process of myCar dies meanwhile, this one does not die with it.
                        context.contentResolver.acquireUnstableContentProviderClient(authority)?.use { if (still()) what(it) else null }
                    }
                } catch (e: Exception) {
                    Log.w("myGlass", "myCar was asked in vain: ${e.javaClass.simpleName}")
                    null
                },
            )
        }
        return withTimeoutOrNull(DOOR_TIME) { answer.await() }
    }

    /** It was so when the door was found: by now another app may have it. */
    private fun still(): Boolean =
        context.packageManager.resolveContentProvider(authority, PackageManager.ComponentInfoFlags.of(0))?.packageName == app.app && context.packageManager.signs(app)

    companion object {
        /** The authority of the door of [app], as Android says it; null for a version of it without one. */
        fun of(context: Context, app: String): String? = context.packageManager
            .queryIntentContentProviders(Intent(MEDIA).setPackage(app), PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { it.providerInfo }.firstOrNull { it.exported && it.packageName == app }?.authority?.substringBefore(';')
    }
}
