package io.github.sirionero.myglass.friend

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import java.io.File

/**
 * The covers of the songs of the friend, when it is a music app: open to whoever asks, as those of many apps of music are. Who
 * asks for one is written in the log. As [PLAYS_DYING] it dies while one is read; as [PLAYS_HUGE] each is 12,000 pixels a side.
 */
class Covers : ContentProvider() {
    override fun onCreate() = true

    override fun getType(uri: Uri) = "image/png"

    @Synchronized
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val context = context!!
        Log.i("Friend", "The cover ${uri.lastPathSegment} is asked for by $callingPackage")
        if (context.playerIs == PLAYS_DYING) Process.killProcess(Process.myPid())
        val huge = context.playerIs == PLAYS_HUGE
        val file = File(context.cacheDir, "cover-${uri.lastPathSegment}${if (huge) "-huge" else ""}.png")
        if (!file.exists()) file.writeBytes(if (huge) blankPicture(12_000) else cover(uri.lastPathSegment?.toIntOrNull() ?: 0))
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, arguments: Array<String>?, order: String?) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, arguments: Array<String>?) = 0
    override fun delete(uri: Uri, selection: String?, arguments: Array<String>?) = 0

    companion object {
        /** The address of the cover with this [number]. */
        fun of(context: Context, number: Int): Uri = Uri.parse("content://${context.packageName}.covers/$number")
    }
}

/** A cover with nothing of anybody on it: two colours, one into the other, which the number chooses. */
private fun cover(number: Int): ByteArray {
    val side = 600
    val picture = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val (from, to) = if (number % 2 == 1) 0xFF3B2A6B.toInt() to 0xFFE07A5F.toInt() else 0xFF1F6F6B.toInt() to 0xFFF2CC8F.toInt()
    Canvas(picture).drawRect(0f, 0f, side.toFloat(), side.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, side.toFloat(), side.toFloat(), from, to, Shader.TileMode.CLAMP) })
    return java.io.ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
