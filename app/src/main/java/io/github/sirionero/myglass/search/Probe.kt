package io.github.sirionero.myglass.search

import android.Manifest
import android.app.Activity
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import java.util.concurrent.Executors

/** A trial, for the emulator only: what Android gives to a listener, and on which thread. Never for main. */
class Probe : NotificationListenerService() {
    private val lane = Executors.newSingleThreadExecutor { Thread(it, "probe-lane") }

    override fun onListenerConnected() {
        now = this
        say("connected, on ${Thread.currentThread().name}")
        lane.execute { again("connected") }
    }

    override fun onListenerDisconnected() {
        say("disconnected, on ${Thread.currentThread().name}, bound before ${now != null}")
        now = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankings: RankingMap) {
        lane.execute { one("posted", sbn, rankings) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankings: RankingMap, reason: Int) = say("removed ${sbn.packageName} ${sbn.id}, reason $reason")

    fun later(what: () -> Unit) = lane.execute { runCatching(what).onFailure { say("a task threw ${it.javaClass.name}") } }

    fun again(why: String, only: String? = null) {
        val start = SystemClock.uptimeMillis()
        val all = runCatching { activeNotifications.orEmpty() }.getOrElse { return say("$why: reading all threw ${it.javaClass.name}") }
        val middle = SystemClock.uptimeMillis()
        val keys = all.map { it.key }
        val by = runCatching { getActiveNotifications((keys.reversed() + "0|nobody|1|null|10000").toTypedArray()).orEmpty() }.getOrElse { return say("$why: reading by key threw ${it.javaClass.name}") }
        say("$why: on ${Thread.currentThread().name} all ${all.size} in ${middle - start} ms, by key ${by.size} in ${SystemClock.uptimeMillis() - middle} ms, the same keys ${by.map { it.key }.toSet() == keys.toSet()}, in the order asked ${by.map { it.key } == keys.reversed()}")
        for (one in by) if (only != null && only in one.packageName) one(why, one, currentRanking)
    }

    private fun one(why: String, sbn: StatusBarNotification, rankings: RankingMap) {
        val note = sbn.notification
        fun read(what: () -> Any?): String = try {
            when (val it = what()) {
                is Array<*> -> "${it.size} of them"
                else -> it?.toString()?.take(60) ?: "null"
            }
        } catch (e: Throwable) {
            "threw ${e.javaClass.name}"
        }
        val ranking = Ranking()
        val ranked = rankings.getRanking(sbn.key, ranking)
        say(
            "$why ${sbn.packageName} ${sbn.id} flags ${Integer.toHexString(note.flags)} category ${note.category} shortcut ${note.shortcutId} locus ${note.locusId?.id} group ${note.group}" +
                " ranked $ranked conversation ${ranking.isConversation} its shortcut ${ranking.conversationShortcutInfo?.id} badge ${ranking.canShowBadge()}",
        )
        say(
            "  ${sbn.id} template ${read { note.extras.getString(Notification.EXTRA_TEMPLATE) }} | title ${read { note.extras.getCharSequence(Notification.EXTRA_TITLE) }}" +
                " | text ${read { note.extras.getCharSequence(Notification.EXTRA_TEXT) }} | big ${read { note.extras.getCharSequence(Notification.EXTRA_BIG_TEXT) }}" +
                " | conversation ${read { note.extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) }} | people ${read { note.extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) }}",
        )
        say(
            "  ${sbn.id} messages ${read { note.extras.getParcelableArray(Notification.EXTRA_MESSAGES) }}" +
                " typed ${read { note.extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java) }}" +
                " read ${read { Notification.MessagingStyle.Message.getMessagesFromBundleArray(note.extras.getParcelableArray(Notification.EXTRA_MESSAGES)).joinToString { "${it.senderPerson?.name}: ${it.text}" } }}" +
                " | other ${read { note.extras.get("friend.other") }} | lines ${read { note.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES) }}",
        )
    }

    companion object {
        @Volatile var now: Probe? = null

        fun say(what: String) {
            Log.i("myGlass", "PROBE $what")
        }
    }
}

class ProbeActivity : Activity() {
    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        act(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        act(intent)
    }

    override fun onRequestPermissionsResult(request: Int, permissions: Array<String>, results: IntArray) {
        Probe.say("asked for ${permissions.toList()}: ${results.toList()} after ${SystemClock.uptimeMillis() - request} ms")
    }

    private fun act(intent: Intent) {
        val listener = ComponentName(this, Probe::class.java)
        Probe.say("do ${intent.getStringExtra("do")}; allowed ${getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listener)}, connected ${Probe.now != null}")
        when (intent.getStringExtra("do")) {
            "page" -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString()))
            "sms" -> requestPermissions(arrayOf(Manifest.permission.READ_SMS), (SystemClock.uptimeMillis() and 0xffff).toInt())
            "read" -> read()
            "again" -> Probe.now?.run { later { again("again", intent.getStringExtra("only")) } }
            "unbind" -> Probe.now?.requestUnbind()
            "rebind" -> NotificationListenerService.requestRebind(listener)
            "send" -> Probe.now?.run { later { send(intent.getIntExtra("id", 0), intent.getIntExtra("mode", -1)) } }
        }
    }

    private fun read() {
        for (order in listOf("date DESC", "date DESC LIMIT 5")) Probe.say(
            "sms by $order: " + runCatching {
                contentResolver.query(Uri.parse("content://sms"), arrayOf("_id", "thread_id", "address", "date", "type", "body"), null, null, order)?.use { rows ->
                    buildList { while (rows.moveToNext() && size < 20) add((0 until rows.columnCount).joinToString("/") { rows.getString(it) ?: "null" }) }.toString()
                } ?: "no cursor"
            }.getOrElse { it.javaClass.name },
        )
    }

    private fun send(id: Int, mode: Int) {
        val note = Probe.now!!.activeNotifications.first { it.id == id }.notification
        val options = ActivityOptions.makeBasic()
        val how = runCatching {
            if (mode >= 0 && Build.VERSION.SDK_INT >= 34) options.setPendingIntentBackgroundActivityStartMode(mode)
            note.contentIntent.send(this, 0, null, null, null, null, options.toBundle())
            "sent"
        }.getOrElse { it.javaClass.name }
        Probe.say("send $id with mode $mode: $how")
    }
}
