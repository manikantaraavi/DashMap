package com.dashmap.app.web

import com.dashmap.app.data.KeystoreBackedPrefsTest
import com.dashmap.app.service.LiveTuning
import com.dashmap.app.settings.DashMapSettings
import com.dashmap.app.settings.SettingsInUse
import com.dashmap.app.settings.SettingsStore
import com.dashmap.app.settings.WebAudioMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sound of the web server: where Android Auto's sound goes, on the phone only (as always), in the browser only, or
 * in both. Anything but "on the phone only" needs Android Auto to send the sound to DashMap (the media and guidance
 * sinks), and that depends on the mode alone: the browser switch going on and off does not take a new Android Auto
 * session.
 */
class WebAudioSettingsTest {
    @Test
    fun `the sound stays on the phone at first, as it always was`() {
        val s = DashMapSettings()
        assertEquals(WebAudioMode.PHONE, s.webAudio)
        assertFalse(s.audioSinks)
        assertFalse(s.aaConfig.audio)
    }

    @Test
    fun `each mode is kept when saved`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        for (mode in WebAudioMode.entries) {
            SettingsStore(prefs).save(DashMapSettings(webAudio = mode))
            assertEquals(mode, SettingsStore(prefs).load().webAudio)
        }
    }

    @Test
    fun `an unknown stored mode is the phone only`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(DashMapSettings(webAudio = WebAudioMode.BOTH))
        prefs.edit().putString("web_audio", "NOPE").apply()
        assertEquals(WebAudioMode.PHONE, SettingsStore(prefs).load().webAudio)
    }

    @Test
    fun `the sinks are announced by the mode alone, whatever the browser switch says`() {
        for (mode in WebAudioMode.entries) {
            for (switch in listOf(false, true)) {
                assertEquals("browser $switch, $mode", mode != WebAudioMode.PHONE, DashMapSettings(webView = switch, webAudio = mode).audioSinks)
            }
        }
        assertTrue(DashMapSettings(webView = false, webAudio = WebAudioMode.BROWSER).aaConfig.audio)
        assertTrue(DashMapSettings(webView = true, webAudio = WebAudioMode.BOTH).aaConfig.audio)
        assertFalse(DashMapSettings(webView = true, webAudio = WebAudioMode.PHONE).aaConfig.audio)
    }

    @Test
    fun `with the sinks announced the phone plays the sound unless the browser alone is to have it`() {
        assertFalse("phone only: Android Auto plays it itself", DashMapSettings(webView = true, webAudio = WebAudioMode.PHONE).soundOnPhoneViaApp)
        assertTrue("both", DashMapSettings(webView = true, webAudio = WebAudioMode.BOTH).soundOnPhoneViaApp)
        assertTrue("both, browser off", DashMapSettings(webView = false, webAudio = WebAudioMode.BOTH).soundOnPhoneViaApp)
        assertFalse("browser only, browser on: the phone stays mute", DashMapSettings(webView = true, webAudio = WebAudioMode.BROWSER).soundOnPhoneViaApp)
        assertTrue("browser only, browser off: nobody would hear it, so the phone does", DashMapSettings(webView = false, webAudio = WebAudioMode.BROWSER).soundOnPhoneViaApp)
    }

    @Test
    fun `the browser switch alone never takes a new Android Auto session, the mode going to or from the phone only does`() {
        for (mode in WebAudioMode.entries) {
            val off = DashMapSettings(webView = false, webAudio = mode)
            assertFalse("switch on, $mode", LiveTuning.Step.NEW_ANDROID_AUTO_SESSION in LiveTuning.steps(off, off.copy(webView = true)))
            assertFalse("switch off, $mode", LiveTuning.Step.NEW_ANDROID_AUTO_SESSION in LiveTuning.steps(off.copy(webView = true), off))
        }
        val phone = DashMapSettings(webView = true, webAudio = WebAudioMode.PHONE)
        assertTrue(LiveTuning.Step.NEW_ANDROID_AUTO_SESSION in LiveTuning.steps(phone, phone.copy(webAudio = WebAudioMode.BOTH)))
        assertTrue(LiveTuning.Step.NEW_ANDROID_AUTO_SESSION in LiveTuning.steps(phone.copy(webAudio = WebAudioMode.BROWSER), phone))
        val browser = phone.copy(webAudio = WebAudioMode.BROWSER)
        val steps = LiveTuning.steps(browser, browser.copy(webAudio = WebAudioMode.BOTH))
        assertFalse(LiveTuning.Step.NEW_ANDROID_AUTO_SESSION in steps)
        assertEquals(setOf(LiveTuning.Step.WEB), steps)
    }

    @Test
    fun `a new Android Auto session is told the sinks of the settings now, along with the density and the margins`() {
        val running = com.dashmap.app.aa.AaConfig(density = 180, navigation = true, touch = true, media = true, audio = false)
        val browser = DashMapSettings(density = 200, marginW = 10, marginH = 20, webView = true, webAudio = WebAudioMode.BROWSER)
        val on = LiveTuning.sessionConfig(running, browser)
        assertTrue("the sinks are announced", on.audio)
        assertEquals(200, on.density)
        assertEquals(com.dashmap.app.video.AaMargins(10, 20), on.margins)
        assertTrue("what the session was told before and is not about to change stays", on.navigation && on.touch && on.media)
        val off = LiveTuning.sessionConfig(on, browser.copy(webAudio = WebAudioMode.PHONE))
        assertFalse("and they are withdrawn", off.audio)
        assertTrue("the browser switch off does not withdraw them", LiveTuning.sessionConfig(on, browser.copy(webView = false)).audio)
    }

    @Test
    fun `the mode alone, with the browser switch off, takes a new session only to or from the phone only`() {
        val off = DashMapSettings(webView = false)
        val steps = LiveTuning.steps(off, off.copy(webAudio = WebAudioMode.BOTH))
        assertEquals(setOf(LiveTuning.Step.NEW_ANDROID_AUTO_SESSION, LiveTuning.Step.WEB), steps)
    }

    @Test
    fun `the log line of the settings in use says the mode`() {
        // The picture and the reserve's cap come after the mode.
        assertTrue(SettingsInUse.line(DashMapSettings()).contains(" webView=false webTouch=false webAudio=PHONE mapVoice=true saverMap=false fillApps=false videoFrame="))
        assertTrue(SettingsInUse.line(DashMapSettings(webView = true, webAudio = WebAudioMode.BOTH)).contains(" webAudio=BOTH mapVoice=true saverMap=false fillApps=false videoFrame="))
    }
}
