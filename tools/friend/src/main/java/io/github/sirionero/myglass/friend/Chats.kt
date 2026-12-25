package io.github.sirionero.myglass.friend

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Person
import android.content.Context
import android.content.Intent
import android.content.LocusId
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper

/** How many pixels each way the picture has that is far too large: read whole, it takes four bytes for each of them. */
private const val HUGE = 12_000

/** Its conversations, as the apps of messages publish theirs, and one thing that it does and is no conversation. */
internal fun Context.publishChats() {
    val shortcuts = getSystemService(ShortcutManager::class.java)
    val zoe = face(Color.rgb(196, 92, 74))
    shortcuts.dynamicShortcuts = listOf(
        // As Signal does: with a LocusId, and two names.
        chat("zoe", "Zoe", "Zoe Prova", zoe, LocusId("zoe")),
        // The same one, as Telegram has it a second time: nothing says that it is a conversation, but its name.
        chat("zoe-again", "Zoe Prova", "Zoe Prova", zoe, null),
        // And once more, by another name.
        chat("zoe-too", "Zoe P.", "Zoe P.", zoe, LocusId("zoe")),
        chat("olmo", "Olmo", "Olmo Prova", Icon.createWithContentUri(Pictures.blank(HUGE)), LocusId("olmo")),
        chat("huge-20000", "Huge", "Huge 20000", Icon.createWithContentUri(Pictures.blank(20_000)), LocusId("huge-20000")),
        chat("huge-30000", "Huge", "Huge 30000", Icon.createWithContentUri(Pictures.blank(30_000)), LocusId("huge-30000")),
        chat("ines", "Ines", "Ines Prova", face(Color.rgb(74, 122, 196)), LocusId("ines")),
        ShortcutInfo.Builder(this, "note").setShortLabel("New note").setIcon(Icon.createWithResource(this, R.drawable.friend)).setIntent(opens("A new note")).build(),
    )
    message("ines", "Ines Prova")
    // Telegram takes back all that it had published when it starts. What has a message is still kept by Android, and only
    // whoever asks for that too has it.
    Handler(Looper.getMainLooper()).postDelayed({ shortcuts.removeDynamicShortcuts(listOf("ines")) }, 3000)
}

private fun Context.chat(id: String, short: String, long: String, icon: Icon, locus: LocusId?): ShortcutInfo =
    ShortcutInfo.Builder(this, id).setShortLabel(short).setLongLabel(long).setIcon(icon).setIntent(opens("Chat with $long")).run {
        if (locus == null) this else setLocusId(locus).setLongLived(true).setPerson(Person.Builder().setName(long).setKey(locus.id).build())
    }.build()

private fun Context.opens(what: String): Intent = Intent(Intent.ACTION_VIEW, null, this, FriendActivity::class.java).putExtra(OPENS, what)

/** Somebody has written, in the conversation of this [id]. It makes no sound, and covers nothing. */
private fun Context.message(id: String, name: String) {
    val who = Person.Builder().setName(name).setKey(id).build()
    val said = Notification.MessagingStyle(Person.Builder().setName("Me").build()).addMessage("See you later", System.currentTimeMillis(), who)
    getSystemService(NotificationManager::class.java).run {
        createNotificationChannel(NotificationChannel("chats", "Chats", NotificationManager.IMPORTANCE_LOW))
        notify(1, Notification.Builder(this@message, "chats").setSmallIcon(R.drawable.friend).setStyle(said).setShortcutId(id).build())
    }
}

/** A head and two shoulders on a [ground], with around them the room that an icon of any shape may cut away. */
private fun face(ground: Int): Icon {
    val picture = Bitmap.createBitmap(216, 216, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(250, 240, 228) }
    Canvas(picture).run {
        drawColor(ground)
        drawCircle(108f, 88f, 26f, paint)
        drawCircle(108f, 176f, 50f, paint)
    }
    return Icon.createWithAdaptiveBitmap(picture)
}
