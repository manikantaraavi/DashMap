package com.dashmap.app.service

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapsRouteTest {
    private val maps = "com.google.android.apps.maps"

    @After fun tearDown() { MapsRoute.press = null }

    @Test
    fun `only Google Maps' own running navigation is a route`() {
        assertTrue(MapsRoute.isRoute(maps, ongoing = true, category = "navigation"))
        assertFalse(MapsRoute.isRoute(maps, ongoing = false, category = "navigation"))
        assertFalse(MapsRoute.isRoute(maps, ongoing = true, category = "service"))
        assertFalse(MapsRoute.isRoute("com.waze", ongoing = true, category = "navigation"))
    }

    @Test
    fun `only the exit button is pressed`() {
        assertTrue(MapsRoute.isExit("Exit navigation"))
        for (other in listOf(null, "", "Mute", "Send", "Next turn", "Add stops")) assertFalse("$other", MapsRoute.isExit(other))
    }

    @Test
    fun `the stop goes on when there is nobody to press it, or the press fails`() {
        MapsRoute.end()
        var pressed = 0
        MapsRoute.press = { pressed++; error("gone") }
        MapsRoute.end()
        assertEquals(1, pressed)
    }
}
