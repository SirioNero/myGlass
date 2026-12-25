package io.github.sirionero.myglass.search

import android.content.ClipData
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.MediaStore.Audio.AudioColumns
import android.provider.MediaStore.Files.FileColumns
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The files of the phone, from the lists that Android keeps of them. */
class Files(private val context: Context, scope: CoroutineScope) {
    private val pictures = LruCache<Long, Bitmap>(80)

    /** Those that were asked for their picture, and have none: they are not asked again. */
    private val plain = LruCache<Long, Unit>(400)
    internal val all = Shelf(scope, ::stamp, emptyList(), ::forget, ::read)

    /** The songs among them, with what each says of itself, which is not in the list of all the files. */
    internal val songs = Shelf(scope, ::stamp, Songs(emptyList()), ::forget, ::readSongs)

    /**
     * Whether Android lets myGlass see the files. With the Storage Scopes of GrapheneOS it says yes, and then lists
     * only the folders that were given.
     */
    val allowed: Boolean get() = Environment.isExternalStorageManager()

    /** The files that [wanted] finds. When the songs are looked for [apart], those that are found there are not here too. */
    suspend fun find(wanted: Wanted, most: Int, apart: Boolean, goOn: () -> Unit): List<Filed> = all.now().find(wanted, most, if (apart) songs.orNull() else null, goOn)

    suspend fun songs(wanted: Wanted, most: Int, goOn: () -> Unit): List<Filed> = songs.now().findNearly(wanted, most, goOn) { all.orNull().orEmpty() }

    /** Null when Android does not give that list: each of the two is there without the other. */
    private suspend fun <T : Any> Shelf<T>.orNull(): T? = try {
        now()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun forget() {
        pictures.evictAll()
        plain.evictAll()
    }

    /** Changes with every file that comes, goes or changes. */
    private fun stamp(): String = MediaStore.getExternalVolumeNames(context).sorted().joinToString { volume ->
        runCatching { "$volume ${MediaStore.getVersion(context, volume)} ${MediaStore.getGeneration(context, volume)}" }.getOrDefault(volume)
    }

    private fun read(): List<Filed> = read(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), FileColumns.MEDIA_TYPE) { rows, id, name, folder, type, changed ->
        Filed(id, name, folder, type, changed, rows.getInt(MORE))
    }

    private fun readSongs(): Songs {
        val tags = Tags(context.getSystemService(StorageManager::class.java).storageVolumes.mapNotNullTo(HashSet()) { it.directory?.name })
        return Songs(
            read(
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
                AudioColumns.IS_MUSIC, AudioColumns.IS_RECORDING, AudioColumns.TITLE, AudioColumns.ARTIST, AudioColumns.ALBUM,
            ) { rows, id, name, folder, type, changed ->
                val artist = tags.artist(rows.getString(MORE + 3))
                if (!isSong(rows.getInt(MORE) != 0, rows.getInt(MORE + 1) != 0, folder.path, artist)) return@read null
                val song = tags.song(name, folder, rows.getString(MORE + 2), artist, rows.getString(MORE + 4))
                Filed(id, name, folder, type, changed, FileColumns.MEDIA_TYPE_AUDIO, song)
            },
        )
    }

    /** What [file] makes of the rows of one of Android's lists, the newest first. The columns that it asks for come after the others, from [MORE] on. */
    private inline fun read(
        from: Uri,
        vararg more: String,
        file: (rows: Cursor, id: Long, name: String, folder: Folder, type: String, changed: Long) -> Filed?,
    ): List<Filed> {
        val columns = arrayOf(
            FileColumns._ID, FileColumns.DISPLAY_NAME, FileColumns.RELATIVE_PATH, FileColumns.MIME_TYPE, FileColumns.DATE_MODIFIED,
            FileColumns.VOLUME_NAME, *more,
        )
        val folders = HashMap<String, Folder>()
        val types = HashMap<String, String>()
        val list = ArrayList<Filed>()
        // Folders are in the list too, without a type.
        context.contentResolver.query(from, columns, "${FileColumns.MIME_TYPE} IS NOT NULL", null, "${FileColumns.DATE_MODIFIED} DESC")?.use { rows ->
            list.ensureCapacity(rows.count)
            while (rows.moveToNext()) {
                val name = rows.getString(1) ?: continue
                val path = rows.getString(2).orEmpty()
                // What apps keep for themselves is not what somebody is looking for. In Android/media are what the chats
                // received.
                if (name.startsWith('.') || path.startsWith('.') || "/." in path || path.startsWith("Android/data/") || path.startsWith("Android/obb/")) continue
                val volume = rows.getString(5) ?: continue
                val type = rows.getString(3)
                val folder = folders.getOrPut("$volume/$path") { Folder(volume, path) }
                list += file(rows, rows.getLong(0), name, folder, types.getOrPut(type) { type }, rows.getLong(4) * 1000) ?: continue
            }
        }
        return list
    }

    /** A small picture of a photo, of a video or of the record of a song, about [side] pixels wide; null if it has none. */
    suspend fun picture(file: Filed, side: Int): Bitmap? = pictures.get(file.id) ?: if (plain.get(file.id) != null) null else withContext(Dispatchers.IO) {
        // Kept also when the row is not there any more: with the next letter it may be back.
        runCatching { context.contentResolver.loadThumbnail(uri(file), Size(side, side), null) }.getOrNull()
            .also { if (it != null) pictures.put(file.id, it) else plain.put(file.id, Unit) }
    }

    fun pictureNow(file: Filed): Bitmap? = pictures.get(file.id)

    fun open(file: Filed): Intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri(file), file.type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    fun share(file: Filed): Intent {
        val uri = uri(file)
        val send = Intent(Intent.ACTION_SEND).setType(file.type).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(file.name, uri)
        return Intent.createChooser(send, null)
    }

    /** The folder of a file, in the app of Android for files. */
    fun folder(file: Filed): Intent {
        val volumes = context.getSystemService(StorageManager::class.java).storageVolumes
        val root = volumes.firstOrNull { it.mediaStoreVolumeName == file.folder.volume }?.takeIf { !it.isPrimary }?.uuid ?: "primary"
        val folder = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "$root:${file.folder.path.trimEnd('/')}")
        return Intent(Intent.ACTION_VIEW).setDataAndType(folder, DocumentsContract.Document.MIME_TYPE_DIR)
    }

    /**
     * Where Android gives a file to another app: among those of its kind, if it is there. Its type does not say so: a
     * photo in a folder with .nomedia, as those sent in a chat, is only among the files.
     */
    private fun uri(file: Filed): Uri = ContentUris.withAppendedId(
        when (file.media) {
            FileColumns.MEDIA_TYPE_IMAGE -> MediaStore.Images.Media.getContentUri(file.folder.volume)
            FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.getContentUri(file.folder.volume)
            FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.getContentUri(file.folder.volume)
            else -> MediaStore.Files.getContentUri(file.folder.volume)
        },
        file.id,
    )

    private companion object {
        /** After the columns that every list of files is asked for. */
        const val MORE = 6
    }
}
