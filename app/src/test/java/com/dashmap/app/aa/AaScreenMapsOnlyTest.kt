package com.dashmap.app.aa

import com.dashmap.app.video.PictureLook.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** With maps only, a map the net takes for an app (a satellite one) is still the map, until the rider opens something else. */
class AaScreenMapsOnlyTest {
    private val watch = AaScreenWatch(mapsOnly = true) { }
    private var now = 1_000L

    private fun looks(kind: Kind, times: Int = 4) = repeat(times) {
        watch.look(kind, now, AaApp.SPOTIFY)
        now += 1_000
    }

    @Test
    fun `a satellite map taken for an app is the map`() {
        looks(Kind.APPS, 8)
        assertEquals(AaScreen.NAV, watch.screen.value)
        assertFalse("not surely a map: the Navigation key is still sent once", watch.mapSeen)
        looks(Kind.MAP, 1)
        assertTrue(watch.mapSeen)
    }

    @Test
    fun `an app the rider opened is an app, and the Navigation key brings the map back`() {
        looks(Kind.MAP, 8)
        watch.homeSent(now)
        assertEquals(AaScreen.MENU, watch.screen.value)
        now += 3_000
        looks(Kind.APPS)
        assertEquals(AaScreen.APPS, watch.screen.value)
        watch.navSent(now)
        now += 3_000
        looks(Kind.APPS)
        assertEquals(AaScreen.NAV, watch.screen.value)
    }

    @Test
    fun `a new session starts at the map again`() {
        looks(Kind.MAP, 8)
        watch.appSent(now)
        watch.reset()
        looks(Kind.APPS, 8)
        assertEquals(AaScreen.NAV, watch.screen.value)
    }
}
