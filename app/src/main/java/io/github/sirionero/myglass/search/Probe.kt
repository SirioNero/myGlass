package io.github.sirionero.myglass.search

import android.content.ContentUris
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.Process
import android.provider.MediaStore
import android.util.Log
import android.util.Size

/** Only for a run of the Preview on a branch that goes nowhere: what Android gives, of things that the script itself has put there. */
internal object Probe {
    private fun say(what: String) {
        Log.w("myGlass", "PROBE $what")
    }

    private inline fun <T> timed(what: String, work: () -> T): T? {
        val since = System.nanoTime()
        val got = runCatching(work)
        say("$what: ${got.fold({ "$it" }, { "${it.javaClass.simpleName}" })}, in ${(System.nanoTime() - since) / 1_000_000} ms")
        return got.getOrNull()
    }

    fun run(context: Context) {
        val all = Environment.isExternalStorageManager()
        say("Android ${Build.VERSION.SDK_INT} ${Build.VERSION.RELEASE}, all files $all, READ_MEDIA_AUDIO ${context.checkSelfPermission("android.permission.READ_MEDIA_AUDIO")}")
        audio(context)
        if (all) shortcuts(context)
        say("done, all files $all")
    }

    private fun audio(context: Context) {
        val columns = arrayOf(
            "_id", "volume_name", "relative_path", "_display_name", "mime_type", "title", "artist", "album", "album_artist", "duration", "is_music", "is_recording", "is_ringtone",
            "is_notification", "is_alarm", "is_podcast", "is_audiobook",
        )
        val list = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val found = mutableListOf<Pair<Long, String>>()
        val rows = timed("the rows of the audio") {
            context.contentResolver.query(list, columns, null, null, null)!!.use { rows ->
                while (rows.moveToNext()) {
                    found += rows.getLong(0) to rows.getString(1)
                    say("audio " + columns.indices.joinToString { "${columns[it]}=${rows.getString(it)}" })
                }
                rows.count
            }
        }
        say("audio rows $rows")
        val files = mutableMapOf<Long, String>()
        timed("the same among the files, with title, artist and album") {
            context.contentResolver.query(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), arrayOf("_id", "media_type", "_display_name", "title", "artist", "album"), "mime_type LIKE 'audio/%'", null, null)!!.use { rows ->
                while (rows.moveToNext()) files[rows.getLong(0)] = (1..5).joinToString { "${rows.getString(it)}" }
                rows.count
            }
        }
        for ((id, said) in files) say("file $id: $said, among the audio ${found.any { it.first == id }}")
        for ((id, volume) in found) {
            timed("cover of $id as audio") { context.contentResolver.loadThumbnail(ContentUris.withAppendedId(MediaStore.Audio.Media.getContentUri(volume), id), Size(110, 110), null).run { "$width by $height, $config" } }
        }
        found.firstOrNull()?.let { (id, volume) ->
            timed("cover of $id as a file") { context.contentResolver.loadThumbnail(MediaStore.Files.getContentUri(volume, id), Size(110, 110), null).run { "$width by $height, $config" } }
        }
    }

    private fun shortcuts(context: Context) {
        val launcher = context.getSystemService(LauncherApps::class.java)
        say("shortcuts allowed ${launcher.hasShortcutHostPermission()}")
        fun ask(flags: Int) = runCatching { launcher.getShortcuts(ShortcutQuery().setQueryFlags(flags), Process.myUserHandle()) }.onFailure { say("asked with $flags: ${it.javaClass.simpleName}") }.getOrNull().orEmpty()
        val before = ShortcutQuery.FLAG_MATCH_MANIFEST or ShortcutQuery.FLAG_MATCH_DYNAMIC
        timed("without the cached ones") { ask(before).size }
        val all = timed("with the cached ones") { ask(before or ShortcutQuery.FLAG_MATCH_CACHED).size }
        say("shortcuts $all")
        val some = ask(before or ShortcutQuery.FLAG_MATCH_CACHED)
        for (one in some) {
            say("shortcut ${one.`package`} ${one.id}: $one; locus ${one.locusId?.id}, cached ${one.isCached}, dynamic ${one.isDynamic}, categories ${one.categories}, changed ${one.lastChangedTimestamp}, enabled ${one.isEnabled}, short ${one.shortLabel}, long ${one.longLabel}")
        }
        for (one in some.sortedBy { it.id.startsWith("huge") }.sortedBy { it.id == "olmo" || it.id.startsWith("huge") }.sortedBy { it.id.startsWith("huge") }) {
            val heap = Debug.getNativeHeapAllocatedSize()
            say("reading the picture of ${one.id}")
            timed("picture of ${one.id}") {
                launcher.getShortcutIconDrawable(one, 480)?.run {
                    val bytes = (this as? BitmapDrawable)?.bitmap?.allocationByteCount
                    "${javaClass.simpleName} $intrinsicWidth by $intrinsicHeight, $bytes bytes, heap ${(Debug.getNativeHeapAllocatedSize() - heap) / 1_000_000} MB more"
                }
            }
        }
    }
}
