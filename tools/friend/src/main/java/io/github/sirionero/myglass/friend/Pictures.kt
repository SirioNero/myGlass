package io.github.sirionero.myglass.friend

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream

/**
 * The pictures that the friend gives by their address and not by themselves. Android makes those that come with a shortcut
 * small; one of these it reads whole, however large it is, and in the app that wants to show it. Who asks for one is
 * written in the log.
 */
class Pictures : ContentProvider() {
    override fun onCreate() = true

    override fun getType(uri: Uri) = "image/png"

    @Synchronized
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        Log.i("Friend", "The picture ${uri.lastPathSegment} is asked for by $callingPackage")
        val file = File(context!!.cacheDir, "${uri.lastPathSegment}.png")
        if (!file.exists()) file.writeBytes(blankPicture(uri.lastPathSegment!!.toInt()))
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, arguments: Array<String>?, order: String?) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, arguments: Array<String>?) = 0
    override fun delete(uri: Uri, selection: String?, arguments: Array<String>?) = 0

    companion object {
        /** The address of a picture with nothing on it, of [side] pixels each way. */
        fun blank(context: Context, side: Int): Uri = Uri.parse("content://${context.packageName}.pictures/$side")
    }
}

/** A PNG all of one colour. It has a bit for each pixel and they are all the same: it is small however large it is. */
internal fun blankPicture(side: Int): ByteArray {
    val rows = ByteArrayOutputStream()
    DeflaterOutputStream(rows).use { out -> ByteArray(1 + (side + 7) / 8).let { row -> repeat(side) { out.write(row) } } }
    val file = ByteArrayOutputStream()
    DataOutputStream(file).run {
        fun part(name: String, content: ByteArray) {
            val named = name.toByteArray() + content
            writeInt(content.size)
            write(named)
            writeInt(CRC32().apply { update(named) }.value.toInt())
        }
        write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        // One bit for each pixel, black or white.
        part("IHDR", ByteArrayOutputStream().also { DataOutputStream(it).run { writeInt(side); writeInt(side); write(byteArrayOf(1, 0, 0, 0, 0)) } }.toByteArray())
        part("IDAT", rows.toByteArray())
        part("IEND", ByteArray(0))
    }
    return file.toByteArray()
}
