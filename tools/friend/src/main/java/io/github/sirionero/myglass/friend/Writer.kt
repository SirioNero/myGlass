package io.github.sirionero.myglass.friend

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Parcel
import android.os.Parcelable

/** The notifications of its messages, after the one that its conversations have. */
private const val OLMO = 2
private const val ELIA = 3
private const val GROUP = 4
private const val NEWS = 5
private const val BANK = 6
private const val POISON = 7
private const val COPY = 8

/** Notices that nobody wrote, all of them one group. */
private val CROWD = 20..31

/** For the dots of the icons: one that says it is five, one with no words, one that stays, one whose channel wants no dot; and one of many. */
private const val FIVE = 40
private const val WORDLESS = 41
private const val STAYS = 42
private const val UNBADGED = 43
private const val MANY = 44

/**
 * People write to the friend when a check says so, with nothing of it on the screen: what is there meanwhile stays there. Nobody
 * of these is anybody.
 */
class Writer : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getStringExtra(WRITES)) {
            "messages" -> context.messages()
            "crowd" -> context.crowd()
            "poison" -> context.poison()
            "copy" -> context.copy()
            "dots" -> context.dots()
            "many" -> context.notifications.notify(MANY, context.one(MANY, "Many").setContentTitle("Avvisi").setContentText("Tanti avvisi").setNumber(120).build())
            "undots" -> for (one in listOf(FIVE, WORDLESS, STAYS, UNBADGED, MANY)) context.notifications.cancel(one)
            "none" -> context.notifications.cancelAll()
            // One of them was read, or what is bad goes, before what keeps it out of sight.
            "less" -> context.notifications.cancel(ELIA)
            "cure" -> for (one in listOf(POISON) + CROWD) context.notifications.cancel(one)
            // What its ears are to say of the next sentences (Hears.kt): nobody writes anything.
            "hears" -> context.hears(intent)
        }
    }
}

/** What it is told to have written to it, or `less`, `cure`, `undots` and `none` for what goes; or `hears`, what its ears are to say. */
internal const val WRITES = "writes"

private val Context.notifications: NotificationManager
    get() = getSystemService(NotificationManager::class.java).apply {
        createNotificationChannel(NotificationChannel("chats", "Chats", NotificationManager.IMPORTANCE_LOW))
        createNotificationChannel(NotificationChannel("unbadged", "Without dots", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
    }

/** One that a touch opens on what [opens] says: a notification has that, and no name for where it leads. */
private fun Context.one(id: Int, opens: String): Notification.Builder {
    val shows = Intent(Intent.ACTION_VIEW, null, this, FriendActivity::class.java).putExtra(OPENS, opens)
    return Notification.Builder(this, "chats").setSmallIcon(R.drawable.friend)
        .setContentIntent(PendingIntent.getActivity(this, id, shows, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
}

/** What somebody wrote, the last of it so many seconds [ago]: two that write in the same moment would be there in any order. */
private fun chat(name: String, vararg said: String, ago: Int = 0): Notification.MessagingStyle {
    val who = Person.Builder().setName(name).setKey(name).build()
    val now = System.currentTimeMillis()
    return said.foldIndexed(Notification.MessagingStyle(Person.Builder().setName("Me").build())) { at, all, one -> all.addMessage(one, now - (ago + said.size - 1 - at) * 1000L, who) }
}

private fun Context.messages() = notifications.run {
    // In a conversation that Android knows of: its icon, on a Home, opens the same.
    notify(OLMO, one(OLMO, "What Olmo wrote").setGroup("many").setStyle(chat("Olmo Prova", "Domani si va in barca", "Si parte dal molo vecchio", ago = 5)).setShortcutId("olmo").build())
    // In one that nobody knows of: only the notification says what to open.
    notify(ELIA, one(ELIA, "What Elia wrote").setGroup("many").setStyle(chat("Elia Prova", "Al molo ci porta il fornaio")).build())
    // What stands for those two has the same words, and is no message.
    val lines = Notification.InboxStyle().addLine("Olmo Prova: Si parte dal molo vecchio").addLine("Elia Prova: Al molo ci porta il fornaio")
    notify(GROUP, one(GROUP, "All that was written").setGroup("many").setGroupSummary(true).setCategory(Notification.CATEGORY_MESSAGE).setContentTitle("2 messaggi").setStyle(lines).build())
    // Nobody wrote this one.
    notify(NEWS, one(NEWS, "The news").setCategory(Notification.CATEGORY_STATUS).setContentTitle("Avviso").setContentText("Il molo chiude alle otto").build())
    // As many apps write them still: with a word on what it is, and nothing else.
    notify(BANK, one(BANK, "The bank").setCategory(Notification.CATEGORY_MESSAGE).setContentTitle("Banca Prova").setContentText("Il codice per il molo scade").build())
}

/**
 * What the dot of an icon counts and what it doesn't: five of one that says so, and none of one that has no words, of one
 * that stays until its app takes it away, and of one in a channel that wants no dot.
 */
private fun Context.dots() = notifications.run {
    notify(FIVE, one(FIVE, "Five").setContentTitle("Avvisi").setContentText("Cinque avvisi").setNumber(5).build())
    notify(WORDLESS, one(WORDLESS, "No words").build())
    notify(STAYS, one(STAYS, "Stays").setContentTitle("In corso").setContentText("Resta qui").setOngoing(true).build())
    notify(UNBADGED, Notification.Builder(this@dots, "unbadged").setSmallIcon(R.drawable.friend).setContentTitle("Senza pallino").setContentText("Niente pallino").build())
}

/** As an app that shows the text messages of the phone beside its own: this one is there already, from the same number. */
private fun Context.copy() =
    notifications.notify(COPY, one(COPY, "A copy").setCategory(Notification.CATEGORY_MESSAGE).setContentTitle("555-0113").setContentText("Il pontile resta chiuso").build())

private fun Context.crowd() = notifications.run {
    for (id in CROWD) {
        val notice = one(id, "A notice").setCategory(Notification.CATEGORY_STATUS).setContentTitle("Avviso").setContentText("Niente di nuovo")
        notify(id, notice.setGroup("crowd").setGroupSummary(id == CROWD.first).setSortKey("first").build())
    }
}

/**
 * One whose messages are something that only the friend has: whoever else reads them falls, if nothing holds it. Android's own
 * shade would too, again and again, but of a group it gets no more than nine ready: behind the crowd nobody looks at this one there.
 * Who writes has a name of seven letters: one of three is found by chance in the bytes that ART writes for myGlass (messages_quiet).
 */
private fun Context.poison() {
    val one = one(POISON, "Poison").setGroup("crowd").setSortKey("last").setStyle(chat("Ugolino Prova", "Il molo è avvelenato")).build()
    one.extras.putParcelableArray(Notification.EXTRA_MESSAGES, arrayOf(OnlyHere()))
    notifications.notify(POISON, one)
}

/** For whoever else reads it, it is of a class that is not there. */
class OnlyHere : Parcelable {
    override fun describeContents() = 0
    override fun writeToParcel(parcel: Parcel, flags: Int) = parcel.writeString("only here")

    companion object CREATOR : Parcelable.Creator<OnlyHere> {
        override fun createFromParcel(parcel: Parcel) = OnlyHere().also { parcel.readString() }
        override fun newArray(size: Int) = arrayOfNulls<OnlyHere>(size)
    }
}
