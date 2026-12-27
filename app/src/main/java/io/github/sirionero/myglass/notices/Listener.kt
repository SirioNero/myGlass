package io.github.sirionero.myglass.notices

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * What Android brings the notifications to, for who has allowed it on Android's own page. It lives in the process of the Home: if
 * this fell the Home would too, and Android would start both again with the same notification still there. So nothing in one is
 * looked at here, on the main thread: it is handed to [Notices] as it comes. That none of this is missing Android says, but it is
 * not what the Home should fall for.
 */
class Listener : NotificationListenerService() {
    private val notices get() = Notices.of(this)

    override fun onListenerConnected() = notices.connected(this)

    override fun onListenerDisconnected() = notices.gone(this)

    override fun onNotificationPosted(one: StatusBarNotification?, ranking: RankingMap?) {
        if (one != null && ranking != null) notices.posted(this, one, ranking)
    }

    override fun onNotificationRemoved(one: StatusBarNotification?, ranking: RankingMap?) {
        if (one != null) notices.removed(this, one.key)
    }

    override fun onNotificationRankingUpdate(ranking: RankingMap?) {
        if (ranking != null) notices.ranked(this, ranking)
    }
}
