package com.dashmap.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapsOnlyTest {
    @Test
    fun `nothing but the map is left on, and the pace is the light one`() {
        val s = MapsOnly.of(DashMapSettings(videoPace = VideoPace.REAU, webView = true, spokenAlerts = true)).sanitized()
        assertEquals(VideoPace.ORIGINAL, s.videoPace)
        assertEquals(VideoPace.ORIGINAL.fullFps, s.fpsCeiling)
        assertFalse("the internet", s.weatherWanted || s.updateNotice || s.webView)
        assertFalse("recordings", s.recordVideo || s.recordSessions || s.detailedLog)
        assertFalse("other features", s.dashMusic || s.dashCaller || s.answerCalls || s.callCard || s.gemini || s.volumeCard || s.spokenAlerts)
    }

    @Test
    fun `the map does not speak, and the bike's Wi-Fi is only joined while the map is on`() {
        val s = MapsOnly.of(DashMapSettings()).sanitized()
        assertTrue("the voice is taken, and only it", s.aaConfig.muteGuide && !s.aaConfig.audio)
        assertFalse("nobody plays it", s.soundOnPhoneViaApp)
        assertFalse(s.autoJoinWifi)
        assertEquals(5, s.noDashStopMinutes)
        val prefs = com.dashmap.app.data.KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(s)
        assertFalse(SettingsStore(prefs).load().mapVoice)
    }

    @Test
    fun `an update to the quiet settings leaves the others as they were`() {
        val before = DashMapSettings(dashMusic = false, density = 200)
        assertEquals(before.copy(mapVoice = false, autoJoinWifi = false, noDashStopMinutes = 5), MapsOnly.quiet(before))
    }

    @Test
    fun `the fit of the map is left alone`() {
        val before = DashMapSettings()
        assertEquals(before.navFit, MapsOnly.of(before).navFit)
    }
}
