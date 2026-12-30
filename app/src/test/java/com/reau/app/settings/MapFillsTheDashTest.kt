package com.reau.app.settings

import com.reau.app.aa.AaRail
import com.reau.app.aa.AaScreen
import com.reau.app.video.RectPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A new install shows the map alone on every pixel of the dash, with Android Auto's side bar at either side. */
class MapFillsTheDashTest {
    @Test
    fun `the map covers the whole frame and nothing of the side bar shows`() {
        val s = REauSettings()
        val map = s.mappingFor(AaScreen.NAV)
        assertEquals(RectPx(0, 0, s.frameSize.width, s.frameSize.height), map.dest)
        assertFalse("no black edge", map.pastEdge)
        assertTrue("the bar at the left", map.source.x >= AaRail.X_TO)
        assertTrue("the bar at the right", map.source.right <= 800 - AaRail.X_TO)
        assertTrue(map.source.bottom <= 480)
        assertTrue("the picture has no bands over it", map.cover.none)
        assertEquals("a picture not known yet, too", map, s.mappingFor(AaScreen.UNKNOWN))
        assertEquals("and one taken for an app", map, s.mappingFor(AaScreen.APPS))
    }
}
