package io.github.sirionero.myglass.friend

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * What pushes a button for who has the screen read aloud: no finger comes down on it, but Android asks the app for what a touch
 * would do. The Preview turns it on for a moment, and says with a broadcast by which name the button is read. Whether the app
 * did something is written in the log. Asked by another broadcast, it writes there what TalkBack would be told of it instead:
 * what it is, and whether it opens or closes something.
 */
class Reader : AccessibilityService() {
    private val told = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Compose has the name on a node of its own, inside the one that can be pushed.
            val button = rootInActiveWindow?.let { named(it, intent.getStringExtra("name")) }?.let { if (it.isClickable) it else it.parent }
            Log.i("Friend", "The reader has asked for it: ${button?.performAction(AccessibilityNodeInfo.ACTION_CLICK)}")
        }
    }

    private val asked = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val node = rootInActiveWindow?.let { named(it, intent.getStringExtra("name")) }
            val ways = node?.actionList.orEmpty().mapNotNull { WAYS[it.id] }.sorted()
            Log.i("Friend", "The reader is told of it: ${node?.className} ${ways.joinToString(",").ifEmpty { "-" }}")
        }
    }

    private fun named(node: AccessibilityNodeInfo, name: String?): AccessibilityNodeInfo? =
        if (node.contentDescription?.toString() == name) node else (0 until node.childCount).firstNotNullOfOrNull { at -> node.getChild(at)?.let { named(it, name) } }

    override fun onServiceConnected() {
        registerReceiver(told, IntentFilter("$packageName.PUSH"), RECEIVER_EXPORTED)
        registerReceiver(asked, IntentFilter("$packageName.TELL"), RECEIVER_EXPORTED)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterReceiver(told)
        unregisterReceiver(asked)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit
    override fun onInterrupt() = Unit
}

/** What TalkBack can do with a node, by the words that the Preview reads in the log. */
private val WAYS = mapOf(
    AccessibilityNodeInfo.ACTION_CLICK to "click",
    AccessibilityNodeInfo.ACTION_EXPAND to "expand",
    AccessibilityNodeInfo.ACTION_COLLAPSE to "collapse",
)
