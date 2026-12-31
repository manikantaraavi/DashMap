package com.dashmap.app.service

/**
 * Which of the phone's notifications put their app's name on the dash. It never sees a title or a text: only the app, and what kind of
 * notification it is. No Android class in here, so the unit tests run it; the clock is a parameter.
 */
class NotificationRules(private val ownPackage: String) {
    /** What is known of a notification: nothing of what it says. */
    data class Seen(
        val key: String,
        val app: String,
        val category: String?,
        val ongoing: Boolean = false,
        val groupSummary: Boolean = false,
        /** The phone itself makes no sound for it. */
        val silent: Boolean = false,
        /** Posted again under the same key, it asks not to alert again. */
        val alertsOnce: Boolean = false,
    )

    private val shownAtMs = HashMap<String, Long>()
    private val calls = HashSet<String>()
    private val posted = HashSet<String>()

    /**
     * Whether [seen] is shown. A call is ongoing and is posted again each second, so it shows once, until [removed]. Everything else ongoing
     * (music, downloads, the navigation itself) is not news, and an app that posts many in a row shows once per [APP_GAP_MS].
     */
    @Synchronized
    fun shows(seen: Seen, nowMs: Long): Boolean {
        if (seen.app == ownPackage || seen.app == ANDROID_AUTO) return false
        if (seen.category == CATEGORY_CALL) return calls.add(seen.key)
        if (seen.ongoing || seen.groupSummary || seen.category in NOT_NEWS || seen.silent) return false
        if (!posted.add(seen.key) && seen.alertsOnce) return false
        val last = shownAtMs[seen.app]
        if (last != null && nowMs - last < APP_GAP_MS) return false
        shownAtMs[seen.app] = nowMs
        return true
    }

    /** The notification [key] is gone: the next call under the same key is a new one. */
    @Synchronized
    fun removed(key: String) {
        calls.remove(key)
        posted.remove(key)
    }

    /** Android stopped telling of notifications: what was removed meanwhile is not known, so nothing is held as already shown. */
    @Synchronized
    fun forget() {
        calls.clear()
        posted.clear()
    }

    companion object {
        const val APP_GAP_MS = 10_000L

        /** How long the app's name stays on the dash. */
        const val SHOW_MS = 4_000L

        private const val ANDROID_AUTO = "com.google.android.projection.gearhead"

        // Notification.CATEGORY_* written out, as this file has no Android class.
        const val CATEGORY_CALL = "call"
        private val NOT_NEWS = setOf("transport", "progress", "service", "navigation")
    }
}
