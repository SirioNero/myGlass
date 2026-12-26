package io.github.sirionero.myglass.search

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.Telephony.Sms
import android.telephony.PhoneNumberUtils
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.Locale

/**
 * The text messages of the phone. They are read when somebody looks for something in them, and not before: not as the search
 * opens, nor at its first letters. A minute after the last search nothing of them is here any more, and none of it is ever
 * written anywhere.
 */
class TextMessages(private val context: Context, scope: CoroutineScope, private val people: People) : Memory {
    private val all = Shelf(scope, ::stamp, emptyList(), read = ::read)

    /** Whether somebody has begun another search since it was last looked at whether they have changed. */
    @Volatile private var again = false

    val allowed: Boolean get() = context.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    override val there: Boolean get() = all.there

    /** Nobody has typed enough to look for it here: only then they are read. */
    override fun refresh() {
        again = true
    }

    override fun drop() = all.drop()

    override fun turn(on: Boolean) = all.turn(on)

    /** Those that [wanted] finds, with the names of who wrote them if the address book may be read, [named]. */
    suspend fun find(wanted: Wanted, most: Int, named: Boolean): List<SaidIn> {
        val job = currentCoroutineContext()
        // A letter that stops this one leaves that to do.
        val list = if (again) all.fresh().also { again = false } else all.now()
        // Without the names they are found all the same.
        val names = if (!named) null else try {
            people.all.now().byNumber
        } catch (_: Exception) {
            job.ensureActive()
            null
        }
        // From 17 the provider keeps back itself what came with a code.
        val now = if (Build.VERSION.SDK_INT < 37) System.currentTimeMillis() else null
        return list.find(wanted, most, names, ::shown, now) { job.ensureActive() }
    }

    /** A number with its spaces where they are written in this country; the name of a bank stays as it is. */
    private fun shown(number: String): String = PhoneNumberUtils.formatNumber(number, Locale.getDefault().country) ?: number

    /** The same for who has something else to show, and does without them if they can't be read. */
    suspend fun findOrNone(wanted: Wanted, most: Int, named: Boolean): List<SaidIn> = try {
        find(wanted, most, named)
    } catch (_: Exception) {
        currentCoroutineContext().ensureActive()
        emptyList()
    }

    /** Changes with every message that comes or goes. */
    private fun stamp(): Any? = context.contentResolver.query(Sms.CONTENT_URI, arrayOf(Sms._ID), null, null, NEWEST)?.use { rows ->
        rows.count to if (rows.moveToFirst()) rows.getLong(0) else null
    }

    /** Whoever is not the app of the messages is given those that came and those that were sent, and may not ask how many. */
    private fun read(): List<Message> {
        val start = SystemClock.uptimeMillis()
        val who = HashMap<String, Writer>()
        val list = ArrayList<Message>()
        context.contentResolver.query(Sms.CONTENT_URI, arrayOf(Sms._ID, Sms.ADDRESS, Sms.DATE, Sms.TYPE, Sms.BODY), null, null, NEWEST)?.use { rows ->
            while (list.size < MOST && rows.moveToNext()) {
                val type = rows.getInt(3)
                if (type != Sms.MESSAGE_TYPE_INBOX && type != Sms.MESSAGE_TYPE_SENT) continue
                // One that is from nobody can't be answered, nor opened.
                val number = told(rows.getString(1)) ?: continue
                val said = told(rows.getString(4), WRITTEN) ?: continue
                list += Message(rows.getLong(0), who.getOrPut(number) { Writer(number) }, said, rows.getLong(2), mine = type == Sms.MESSAGE_TYPE_SENT)
            }
        }
        // How long it takes on a phone nobody knows but the phone; and of what was read nothing is said, not even how much it is.
        Log.i("myGlass", "The text messages were read in ${SystemClock.uptimeMillis() - start} ms")
        return list
    }

    private companion object {
        /** So many of them, the newest: in years of messages the rest is looked for by nobody, and takes its time and its place. */
        const val MOST = 10_000
        const val NEWEST = "${Sms.DATE} DESC"
    }
}
