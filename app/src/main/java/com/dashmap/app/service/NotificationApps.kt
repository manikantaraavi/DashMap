package com.dashmap.app.service

import android.app.Notification
import android.app.NotificationManager
import android.content.pm.ApplicationInfo
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat
import com.dashmap.app.util.MonotonicClock

/** Where the name of the app that notified goes: the running projection's listener, or nobody. */
object NotificationNames {
    @Volatile var listener: ((String) -> Unit)? = null

    /** Takes [mine] away; a newer projection's listener stays. */
    fun release(mine: (String) -> Unit) {
        if (listener === mine) listener = null
    }
}

/**
 * Android tells this service of each notification once the rider allows it in Android's settings. Only the app's name is taken from it, to show
 * on the dash: the title and the text are never read, kept, logged or sent. With no projection running it does nothing.
 * When the rider presses Stop it also presses the exit button of Google Maps' own navigation notification ([MapsRoute]).
 */
class NotificationApps : NotificationListenerService() {
    private val rules by lazy { NotificationRules(packageName) }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        val show = NotificationNames.listener ?: return
        val posted = sbn ?: return
        val notification = posted.notification ?: return
        val seen = NotificationRules.Seen(
            key = posted.key,
            app = posted.packageName,
            category = notification.category,
            ongoing = posted.isOngoing,
            groupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            silent = isSilent(posted.key, rankingMap),
            alertsOnce = notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0,
        )
        if (rules.shows(seen, MonotonicClock.nowMs())) show(nameOf(posted.packageName, notification))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let { rules.removed(it.key) }
    }

    override fun onListenerConnected() {
        MapsRoute.press = ::pressMapsExit
    }

    override fun onListenerDisconnected() {
        MapsRoute.press = null
        rules.forget()
    }

    /** True when Google Maps was navigating and its exit button was pressed. */
    private fun pressMapsExit(): Boolean {
        val route = activeNotifications.orEmpty().firstOrNull { MapsRoute.isRoute(it.packageName, it.isOngoing, it.notification?.category) } ?: return false
        val exit = route.notification.actions.orEmpty().firstOrNull { MapsRoute.isExit(it.title) }?.actionIntent ?: return false
        exit.send()
        return true
    }

    /** Under the default importance the phone shows it without a sound; not known counts as not silent. */
    private fun isSilent(key: String, map: RankingMap?): Boolean {
        val ranking = Ranking()
        return map?.getRanking(key, ranking) == true && ranking.importance in 0 until NotificationManager.IMPORTANCE_DEFAULT
    }

    /** The app's name as the phone shows it. If Android hides the app from DashMap, the app's details inside the notification have it. */
    private fun nameOf(app: String, notification: Notification): String {
        val info = runCatching { packageManager.getApplicationInfo(app, 0) }.getOrNull()
            ?: runCatching { BundleCompat.getParcelable(notification.extras, APP_INFO, ApplicationInfo::class.java) }.getOrNull()
        return info?.let { runCatching { packageManager.getApplicationLabel(it).toString() }.getOrNull() } ?: app
    }

    private companion object {
        /** Notification.EXTRA_BUILDER_APPLICATION_INFO, hidden from the SDK. */
        const val APP_INFO = "android.appInfo"
    }
}
