package com.dashmap.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRulesTest {
    private val rules = NotificationRules("com.dashmap.app")
    private fun seen(app: String = "com.whatsapp", key: String = "k", category: String? = "msg", ongoing: Boolean = false, summary: Boolean = false) =
        NotificationRules.Seen(key, app, category, ongoing, summary)

    @Test
    fun `a message shows, and more from the same app wait for the gap`() {
        assertTrue(rules.shows(seen(), 0))
        assertFalse(rules.shows(seen(key = "k2"), NotificationRules.APP_GAP_MS - 1))
        assertTrue("another app does not wait", rules.shows(seen(app = "com.google.android.gm"), 1))
        assertTrue(rules.shows(seen(key = "k3"), NotificationRules.APP_GAP_MS))
    }

    @Test
    fun `what is not news does not show, nor does it start the gap`() {
        assertFalse(rules.shows(seen(ongoing = true), 0))
        assertFalse(rules.shows(seen(summary = true), 0))
        for (category in listOf("transport", "progress", "service", "navigation")) assertFalse(category, rules.shows(seen(category = category), 0))
        assertFalse(rules.shows(seen(app = "com.dashmap.app"), 0))
        assertFalse(rules.shows(seen(app = "com.google.android.projection.gearhead"), 0))
        assertTrue(rules.shows(seen(category = null), 0))
    }

    @Test
    fun `a call shows once however often it is posted, and the next call shows again`() {
        val call = seen(app = "com.google.android.dialer", category = "call", ongoing = true)
        assertTrue(rules.shows(call, 0))
        assertFalse(rules.shows(call, 60_000))
        rules.removed(call.key)
        assertTrue(rules.shows(call, 61_000))
    }

    @Test
    fun `what the phone keeps silent does not show, nor does it start the gap`() {
        assertFalse(rules.shows(seen().copy(silent = true), 0))
        assertTrue(rules.shows(seen(), 1))
    }

    @Test
    fun `an update that asks not to alert again does not show again until it was removed`() {
        val updating = seen().copy(alertsOnce = true)
        assertTrue(rules.shows(updating, 0))
        assertFalse(rules.shows(updating, 60_000))
        assertTrue("a new message under the same key does", rules.shows(seen(), 120_000))
        rules.removed(updating.key)
        assertTrue(rules.shows(updating, 180_000))
    }

    @Test
    fun `a call whose end was missed while disconnected does not hide the next one`() {
        val call = seen(category = "call", ongoing = true)
        assertTrue(rules.shows(call, 0))
        rules.forget()
        assertTrue(rules.shows(call, 1_000))
    }
}
