package com.dashmap.app.service

import android.app.Notification
import com.dashmap.app.data.RideDiagnostics

/**
 * Google Maps goes on navigating by itself, GPS and all, after Android Auto ends. When the rider presses Stop, the exit button of its own notification is pressed.
 * It needs the notification access that the app names need; without it, or with a button it does not know, nothing is pressed.
 */
internal object MapsRoute {
    private const val MAPS = "com.google.android.apps.maps"
    private val EXIT = Regex("""\b(exit|end|stop)\b""", RegexOption.IGNORE_CASE)

    /** The notification listener's way to press it; null while Android has not connected it. */
    @Volatile var press: (() -> Boolean)? = null

    fun isRoute(app: String, ongoing: Boolean, category: String?): Boolean = app == MAPS && ongoing && category == Notification.CATEGORY_NAVIGATION

    fun isExit(button: CharSequence?): Boolean = button != null && EXIT.containsMatchIn(button)

    fun end() {
        val ended = press?.let { runCatching(it) } ?: return
        ended.onSuccess { if (it) RideDiagnostics.log("projection", "stop: Google Maps' navigation was ended too") }
            .onFailure { RideDiagnostics.warn("projection", "stop: Google Maps' navigation could not be ended: $it") }
    }
}
