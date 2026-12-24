package io.github.sirionero.myglass.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Nickname
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The address book of the phone. */
class People(private val context: Context, scope: CoroutineScope) {
    private val shelf = Shelf(scope, { Any() }, ::read)
    private val faces = LruCache<Long, Bitmap>(40)

    val allowed: Boolean get() = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun refresh() = shelf.refresh()

    fun drop() {
        shelf.drop()
        faces.evictAll()
    }

    suspend fun find(wanted: Wanted, most: Int): List<Person> = shelf.all().people(wanted, most)

    private class Card(val key: String, val name: String, val photo: String?) {
        var nick: String? = null
        var work: String? = null
        val numbers = ArrayList<String>()
    }

    private fun read(): List<Named<Person>> {
        val columns = arrayOf(Data.CONTACT_ID, Data.LOOKUP_KEY, Data.DISPLAY_NAME_PRIMARY, Data.MIMETYPE, Data.DATA1, Data.IS_SUPER_PRIMARY, Data.PHOTO_THUMBNAIL_URI)
        val kinds = arrayOf(StructuredName.CONTENT_ITEM_TYPE, Phone.CONTENT_ITEM_TYPE, Nickname.CONTENT_ITEM_TYPE, Organization.CONTENT_ITEM_TYPE)
        val cards = LinkedHashMap<Long, Card>()
        context.contentResolver.query(
            Data.CONTENT_URI, columns, "${Data.MIMETYPE} IN (?, ?, ?, ?)", kinds, "${Data.SORT_KEY_PRIMARY}, ${Data._ID}",
        )?.use { rows ->
            while (rows.moveToNext()) {
                val name = rows.getString(2) ?: continue
                val card = cards.getOrPut(rows.getLong(0)) { Card(rows.getString(1).orEmpty(), name, rows.getString(6)) }
                val value = rows.getString(4)?.trim().orEmpty()
                if (value.isEmpty()) continue
                when (rows.getString(3)) {
                    // The number that was chosen for this person, before the others.
                    Phone.CONTENT_ITEM_TYPE -> if (value !in card.numbers) card.numbers.add(if (rows.getInt(5) != 0) 0 else card.numbers.size, value)
                    Nickname.CONTENT_ITEM_TYPE -> card.nick = value
                    Organization.CONTENT_ITEM_TYPE -> card.work = value
                }
            }
        }
        return cards.map { (id, card) -> Person(id, card.key, card.name, card.nick, card.work, card.numbers, card.photo) }.named()
    }

    suspend fun face(person: Person): Bitmap? {
        val photo = person.photo ?: return null
        return faces.get(person.id) ?: withContext(Dispatchers.IO) {
            runCatching { ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, Uri.parse(photo))) }.getOrNull()
                ?.also { faces.put(person.id, it) }
        }
    }

    fun faceNow(person: Person): Bitmap? = faces.get(person.id)

    fun open(person: Person): Intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(person.id, person.key))

    companion object {
        /** Android's phone with the number written, for the user to call. */
        fun call(number: String): Intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))

        fun write(number: String): Intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
    }
}
