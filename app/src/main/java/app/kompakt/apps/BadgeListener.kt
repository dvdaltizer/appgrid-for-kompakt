package app.kompakt.apps

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.kompakt.apps.model.Badges

/**
 * Counts each app's notifications for the grid's badges. It runs only once the user has turned on App Grid in
 * Android's Notification access, and reads two things from a notification: which app posted it, and what kind it is.
 * Never its words, and nothing is sent anywhere. It takes notifications off the phone only when the user clears them. Its key is only ever used scrambled ([Badges.id]).
 *
 * The same kinds count as in MuditaOS's own inbox: not a group's summary (its notifications are counted themselves),
 * and not the standing ones (a player, a step counter, a download). Nor any on a channel whose badge is turned off,
 * in the app or in Android's settings.
 */
class BadgeListener : NotificationListenerService() {

    override fun onListenerConnected() {
        Badges.load(this)
        // Everything on the phone now, read once. If Android can't hand it over (too much at once), carry on from here.
        val active = runCatching { activeNotifications }.getOrNull()
        val ranks = runCatching { currentRanking }.getOrNull()
        Badges.listening(active?.filter { counts(it, ranks) }?.associate { Badges.id(it.key) to it.packageName }, this)
    }

    override fun onListenerDisconnected() { Badges.notListening() }

    override fun onNotificationPosted(sbn: StatusBarNotification?, ranks: RankingMap?) {
        sbn ?: return
        Badges.posted(Badges.id(sbn.key), sbn.packageName, counts(sbn, ranks))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, ranks: RankingMap?, reason: Int) {
        sbn ?: return
        // Taken by a listener: MuditaOS's inbox has it now, so it's still waiting. Anything else has dealt with it.
        Badges.removed(Badges.id(sbn.key), taken = reason == REASON_LISTENER_CANCEL || reason == REASON_LISTENER_CANCEL_ALL)
    }

    /** Takes [pkg]'s notifications off the phone, or every app's when it's null: only the kinds a badge counts. */
    fun clear(pkg: String?) {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val ranks = runCatching { currentRanking }.getOrNull()
        for (sbn in active) if ((pkg == null || sbn.packageName == pkg) && counts(sbn, ranks)) runCatching { cancelNotification(sbn.key) }
    }

    private fun counts(sbn: StatusBarNotification, ranks: RankingMap?): Boolean {
        if (sbn.packageName == packageName) return false
        if (sbn.notification.flags and STANDING != 0) return false
        val rank = Ranking()
        return ranks == null || !ranks.getRanking(sbn.key, rank) || rank.canShowBadge()
    }

    private companion object {
        const val STANDING = Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_FOREGROUND_SERVICE or
            Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
    }
}
