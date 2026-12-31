package com.dashmap.app.service

import com.dashmap.app.aa.AaScreen
import com.dashmap.app.settings.Fit
import com.dashmap.app.settings.FitParams
import com.dashmap.app.settings.DashMapSettings
import com.dashmap.app.video.FrameFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The projection follows Android Auto's screen with its fit. */
class FitFollowerTest {
    private val menu = FitParams(Fit.CROP, 74, 150, -50, 0, 0)
    private val remapped = mutableListOf<FrameFit.Mapping>()
    private val said = mutableListOf<String>()

    private fun follower(settings: DashMapSettings?) = FitFollower({ settings }, { remapped += it }, { said += it })

    @Test
    fun `the menu and the apps show whole, whatever fit was kept for the menu`() {
        val s = DashMapSettings(menuFit = menu)
        val f = follower(s)
        f.on(AaScreen.MENU)
        f.on(AaScreen.APPS)
        assertEquals(listOf(s.mapping, s.mapping), remapped)
        assertTrue(said.first(), said.first().contains("app menu"))
    }

    @Test
    fun `with every app filling the dash, the apps take the map's fit and the menu still shows whole`() {
        val s = DashMapSettings(menuFit = menu, fillApps = true)
        val f = follower(s)
        f.on(AaScreen.MENU)
        f.on(AaScreen.APPS)
        assertEquals(listOf(s.mapping, s.navMapping), remapped)
    }

    @Test
    fun `navigation follows its own fit and the log names each screen`() {
        val s = DashMapSettings(menuFit = menu, navFit = FitParams(Fit.CROP, 70, 12, 40, 2, -3))
        val f = follower(s)
        f.on(AaScreen.NAV)
        f.on(AaScreen.APPS)
        assertEquals(listOf(s.navMapping, s.mapping), remapped)
        assertTrue(said.toString(), "navigation" in said[0] && "the apps" in said[1])
    }

    @Test
    fun `not known yet, the full circle`() {
        val s = DashMapSettings(menuFit = menu)
        follower(s).on(AaScreen.UNKNOWN)
        assertEquals(listOf(s.navMapping), remapped)
    }

    @Test
    fun `without the settings (a test's sides) nothing is touched`() {
        follower(null).on(AaScreen.MENU)
        assertEquals(emptyList<FrameFit.Mapping>(), remapped)
    }
}
