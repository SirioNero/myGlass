package io.github.sirionero.myglass.friend

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import android.content.Intent
import android.content.LocusId
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Parcel
import android.os.Parcelable
import android.util.Log

/** Something that only the friend has: for whoever else reads it, it is of a class that is not there. */
class OnlyHere : Parcelable {
    override fun describeContents() = 0
    override fun writeToParcel(parcel: Parcel, flags: Int) = parcel.writeString("only here")

    companion object CREATOR : Parcelable.Creator<OnlyHere> {
        override fun createFromParcel(parcel: Parcel) = OnlyHere().also { parcel.readString() }
        override fun newArray(size: Int) = arrayOfNulls<OnlyHere>(size)
    }
}

/** A trial: notifications of every kind, well made and badly made. */
internal fun Context.writeTrial() {
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel("chats", "Chats", NotificationManager.IMPORTANCE_LOW))
    val me = Person.Builder().setName("Me").build()
    val ada = Person.Builder().setName("Ada Prova").setKey("ada").build()
    val opens = { what: String -> Intent(Intent.ACTION_VIEW, null, this, FriendActivity::class.java).putExtra(OPENS, what) }
    val touched = { id: Int -> PendingIntent.getActivity(this, id, opens("Notification $id"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
    val shortcuts = getSystemService(ShortcutManager::class.java)
    shortcuts.pushDynamicShortcut(
        ShortcutInfo.Builder(this, "ada").setShortLabel("Ada").setLongLabel("Ada Prova").setIcon(Icon.createWithResource(this, R.drawable.friend))
            .setIntent(opens("Chat with Ada Prova")).setLocusId(LocusId("ada")).setLongLived(true).setPerson(ada).build(),
    )
    fun plain(id: Int) = Notification.Builder(this, "chats").setSmallIcon(R.drawable.friend).setContentIntent(touched(id))
    fun chat(text: String) = Notification.MessagingStyle(me).addMessage(text, System.currentTimeMillis(), ada)
    fun put(id: Int, note: Notification) = runCatching { manager.notify(id, note) }.onFailure { Log.w("Friend", "notification $id: ${it.javaClass.name}") }
    put(11, plain(11).setStyle(chat("Ci vediamo al molo dopo la regata")).setShortcutId("ada").build())
    put(12, plain(12).setStyle(chat("Ho lasciato le chiavi dal fornaio")).build())
    put(13, plain(13).setGroup("many").setGroupSummary(true).setStyle(Notification.InboxStyle().addLine("Ada: regata").addLine("Ada: chiavi").setSummaryText("2 messaggi")).setContentTitle("2 messaggi").build())
    put(14, plain(14).setGroup("many").setCategory(Notification.CATEGORY_MESSAGE).setContentTitle("Ada Prova").setContentText("La barca parte alle nove").build())
    put(15, plain(15).setCategory(Notification.CATEGORY_MESSAGE).setContentTitle("Banca Prova").setContentText("Il tuo codice di verifica: 482913. Non darlo a nessuno.").build())
    val keys = listOf(
        Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_MESSAGES, Notification.EXTRA_TEMPLATE,
        Notification.EXTRA_CONVERSATION_TITLE, "friend.other", Notification.EXTRA_TITLE_BIG, Notification.EXTRA_SUB_TEXT, Notification.EXTRA_TEXT_LINES,
    )
    for ((at, key) in keys.withIndex()) {
        // With Android 15 this one takes down Android's own shade, again and again.
        if (key == Notification.EXTRA_MESSAGES && android.os.Build.VERSION.SDK_INT < 36) continue
        // As a message, and as a plain one.
        put(21 + at, plain(21 + at).setStyle(chat("Avvelenata in $key")).build().apply { poison(key) })
        put(41 + at, plain(41 + at).setContentTitle("Prova").setContentText("Avvelenata in $key").build().apply { poison(key) })
    }
}

private fun Notification.poison(key: String) {
    if (key == Notification.EXTRA_MESSAGES) extras.putParcelableArray(key, arrayOf(OnlyHere())) else extras.putParcelable(key, OnlyHere())
}
