package com.dashmap.app.settings

import com.dashmap.app.aa.AaRail
import com.dashmap.app.aa.AaScreen
import com.dashmap.app.video.RectPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A new install shows the map alone on every pixel of the dash, with Android Auto's side bar at either side. */
class MapFillsTheDashTest {
    @Test
    fun `the map covers the whole frame and nothing of the side bar shows`() {
        val s = DashMapSettings()
        val map = s.mappingFor(AaScreen.NAV)
        assertEquals(RectPx(0, 0, s.frameSize.width, s.frameSize.height), map.dest)
        assertFalse("no black edge", map.pastEdge)
        assertTrue("the bar at the left", map.source.x >= AaRail.X_TO)
        assertTrue("the bar at the right", map.source.right <= 800 - AaRail.X_TO)
        assertTrue(map.source.bottom <= 480)
        assertTrue("the picture has no bands over it", map.cover.none)
        assertEquals("a picture not known yet, too", map, s.mappingFor(AaScreen.UNKNOWN))
    }

    @Test
    fun `the apps show whole, or fill the dash too when the rider asks`() {
        val s = DashMapSettings()
        assertEquals("nothing cut off, like the menu", s.mappingFor(AaScreen.MENU), s.mappingFor(AaScreen.APPS))
        assertEquals("all of Android Auto's picture", RectPx(0, 0, 800, 480), s.mappingFor(AaScreen.APPS).source)
        val full = s.copy(fillApps = true)
        assertEquals(full.mappingFor(AaScreen.NAV), full.mappingFor(AaScreen.APPS))
        assertEquals("the menu stays whole", s.mappingFor(AaScreen.MENU), full.mappingFor(AaScreen.MENU))
        assertTrue("a map that is on takes the change at once", s.refitNeeded(full))
        StoredKey.assertKeptUnder("fillApps", { DashMapSettings(fillApps = it) }, { it.fillApps })
    }
}
