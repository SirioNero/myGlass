@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.core.app
interface OnNewIntentProvider {
    fun addOnNewIntentListener(listener: androidx.core.util.Consumer<android.content.Intent>)
    fun removeOnNewIntentListener(listener: androidx.core.util.Consumer<android.content.Intent>)
}
