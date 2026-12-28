package android.support.v4.media

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle

class MediaBrowserCompat(context: Context, service: ComponentName, callback: ConnectionCallback, hints: Bundle?) {
    open class ConnectionCallback {
        open fun onConnected() {}
        open fun onConnectionFailed() {}
        open fun onConnectionSuspended() {}
    }
    abstract class SearchCallback {
        open fun onSearchResult(query: String, extras: Bundle?, items: List<MediaItem>) {}
        open fun onError(query: String, extras: Bundle?) {}
    }
    class MediaDescriptionCompat(val title: CharSequence?, val subtitle: CharSequence?, val iconUri: Uri?, val extras: Bundle? = null)
    class MediaItem(val mediaId: String?, val isPlayable: Boolean, val description: MediaDescriptionCompat)
    class Token(val token: Any?)
    val isConnected: Boolean get() = false
    val sessionToken: Token get() = Token(null)
    fun connect() {}
    fun disconnect() {}
    fun search(query: String, extras: Bundle?, callback: SearchCallback) {}
}
