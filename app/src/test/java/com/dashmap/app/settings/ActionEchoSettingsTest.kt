package com.dashmap.app.settings

import com.dashmap.app.data.KeystoreBackedPrefsTest
import com.dashmap.app.service.LiveTuning
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two switches of P30 Eco, the action's name in the dash's title ("actionEcho", on by default) and the joystick's legend on its video
 * ("joystickLegend", on until 21/11/2026, off by default since then: the owner's phone's settings made the defaults): kept, taken while running, named with letters only, logged with the settings in use and in the settings screen in the three languages.
 */
class ActionEchoSettingsTest {
    @Test
    fun `the echo comes on and the legend comes off (21-11-2026) on a new install and with nothing stored`() {
        val fresh = DashMapSettings()
        assertTrue(fresh.actionEcho)
        assertFalse(fresh.joystickLegend)
        val loaded = SettingsStore(KeystoreBackedPrefsTest.FakePrefs()).load()
        assertTrue(loaded.actionEcho)
        assertFalse(loaded.joystickLegend)
        assertTrue(fresh.sanitized().actionEcho && !fresh.sanitized().joystickLegend)
    }

    @Test
    fun `the rider's choice is kept, each on its own`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(DashMapSettings(actionEcho = false, joystickLegend = true))
        SettingsStore(prefs).load().let {
            assertFalse(it.actionEcho)
            assertTrue("the other is kept on", it.joystickLegend)
        }
        SettingsStore(prefs).save(DashMapSettings(actionEcho = true, joystickLegend = false))
        SettingsStore(prefs).load().let {
            assertTrue(it.actionEcho)
            assertFalse(it.joystickLegend)
        }
        SettingsStore(prefs).save(DashMapSettings(actionEcho = false, joystickLegend = false))
        SettingsStore(prefs).load().let { assertFalse(it.actionEcho || it.joystickLegend) }
        SettingsStore(prefs).save(DashMapSettings(actionEcho = true, joystickLegend = true))
        SettingsStore(prefs).load().let { assertTrue(it.actionEcho && it.joystickLegend) }
    }

    @Test
    fun `a change is taken by the running projection at the next tap, as the joystick page is`() {
        val before = DashMapSettings()
        assertEquals(setOf(LiveTuning.Step.JOYSTICK), LiveTuning.steps(before, before.copy(actionEcho = false)))
        assertEquals(setOf(LiveTuning.Step.JOYSTICK), LiveTuning.steps(before, before.copy(joystickLegend = true)))
        assertEquals(emptySet<LiveTuning.Step>(), LiveTuning.steps(before, before.copy()))
    }

    @Test
    fun `the settings line of the ride log says both, with names of letters only`() {
        val line = SettingsInUse.line(DashMapSettings())
        assertTrue(line, " actionEcho=true joystickLegend=false " in line)
        val off = SettingsInUse.line(DashMapSettings(actionEcho = false, joystickLegend = true))
        assertTrue(off, " actionEcho=false joystickLegend=true " in off)
        for (name in listOf("actionEcho", "joystickLegend")) assertTrue(name, name.all { it.isLetter() })
        assertEquals(listOf("actionEcho: true -> false"), DashMapSettings().changesTo(DashMapSettings(actionEcho = false)))
    }

    @Test
    fun `the key names of the new settings are made of letters`() {
        StoredKey.assertKeptUnder("actionEcho", { DashMapSettings(actionEcho = it) }, { it.actionEcho })
        StoredKey.assertKeptUnder("joystickLegend", { DashMapSettings(joystickLegend = it) }, { it.joystickLegend })
    }
}
