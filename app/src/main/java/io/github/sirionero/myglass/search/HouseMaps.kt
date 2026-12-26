package io.github.sirionero.myglass.search

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log

/** A place that says only that it is one: who opens it, opens places. */
private const val SOME_PLACE = "geo:0,0?q=0,0"

private val DEFAULT_ONLY = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())

/**
 * The maps of the phone, as Android says them now. The one that opens a place by itself is the one that Android would start:
 * when it would ask the person with which, what it starts is the window in which it asks, which is none of the maps. They are
 * all to be seen, as every app with an icon is (the queries of the manifest).
 */
internal class PhoneMaps(private val packages: PackageManager) : Maps {
    private val place = Intent(Intent.ACTION_VIEW, Uri.parse(SOME_PLACE))
    private val all = packages.queryIntentActivities(place, DEFAULT_ONLY).map { it.activityInfo.packageName }.toSet()

    override val first: String? = packages.resolveActivity(place, DEFAULT_ONLY)?.activityInfo?.packageName?.takeIf { it in all }
    override val any: Boolean get() = all.isNotEmpty()

    override fun takes(app: String, action: String, address: String): Boolean =
        packages.queryIntentActivities(Intent(action, Uri.parse(address)).setPackage(app), DEFAULT_ONLY).isNotEmpty()
}

/** Opens what the arrow of somebody opens; false if there was nothing to open it, as a map that has gone meanwhile. */
internal fun Context.openMap(way: Way): Boolean = try {
    startActivity(Intent(way.action, Uri.parse(way.address)).apply {
        way.app?.let(::setPackage)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })
    true
} catch (e: ActivityNotFoundException) {
    Log.w("myGlass", "No map to open: ${e.javaClass.simpleName}")
    false
}
