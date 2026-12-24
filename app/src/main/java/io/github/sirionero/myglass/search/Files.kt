package io.github.sirionero.myglass.search

import android.content.ClipData
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The files of the phone, from the list that Android keeps of them. */
class Files(private val context: Context, scope: CoroutineScope) {
    private val shelf = Shelf(scope, ::stamp, ::read)
    private val pictures = LruCache<Long, Bitmap>(80)

    /**
     * Whether Android lets myGlass see the files. With the Storage Scopes of GrapheneOS it says yes, and then lists
     * only the folders that were given.
     */
    val allowed: Boolean get() = Environment.isExternalStorageManager()

    fun refresh() = shelf.refresh()

    fun drop() {
        shelf.drop()
        pictures.evictAll()
    }

    suspend fun find(wanted: Wanted, most: Int, goOn: () -> Unit): List<Filed> = shelf.all().find(wanted, most, goOn)

    /** Changes with every file that comes, goes or changes. */
    private fun stamp(): String = MediaStore.getExternalVolumeNames(context).sorted().joinToString { volume ->
        runCatching { "$volume ${MediaStore.getVersion(context, volume)} ${MediaStore.getGeneration(context, volume)}" }.getOrDefault(volume)
    }

    private fun read(): List<Filed> {
        val columns = arrayOf(
            FileColumns._ID, FileColumns.DISPLAY_NAME, FileColumns.RELATIVE_PATH, FileColumns.MIME_TYPE, FileColumns.DATE_MODIFIED,
            FileColumns.VOLUME_NAME, FileColumns.MEDIA_TYPE,
        )
        val folders = HashMap<String, Folder>()
        val types = HashMap<String, String>()
        val list = ArrayList<Filed>()
        // Folders are in the list too, without a type.
        context.contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), columns, "${FileColumns.MIME_TYPE} IS NOT NULL", null,
            "${FileColumns.DATE_MODIFIED} DESC",
        )?.use { rows ->
            list.ensureCapacity(rows.count)
            while (rows.moveToNext()) {
                val name = rows.getString(1) ?: continue
                val path = rows.getString(2).orEmpty()
                // What apps keep for themselves is not what somebody is looking for. In Android/media are what the chats
                // received.
                if (name.startsWith('.') || path.startsWith('.') || "/." in path || path.startsWith("Android/data/") || path.startsWith("Android/obb/")) continue
                val volume = rows.getString(5) ?: continue
                val type = rows.getString(3)
                list += Filed(
                    rows.getLong(0), name, folders.getOrPut("$volume/$path") { Folder(volume, path) }, types.getOrPut(type) { type }, rows.getLong(4) * 1000,
                    rows.getInt(6),
                )
            }
        }
        return list
    }

    /** A small picture of a photo or a video, about [side] pixels wide; null if it has none. */
    suspend fun picture(file: Filed, side: Int): Bitmap? = pictures.get(file.id) ?: withContext(Dispatchers.IO) {
        // Kept also when the row is not there any more: with the next letter it may be back.
        runCatching { context.contentResolver.loadThumbnail(uri(file), Size(side, side), null) }.getOrNull()?.also { pictures.put(file.id, it) }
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
}
