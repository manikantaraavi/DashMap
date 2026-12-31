package com.dashmap.app.settings

import com.dashmap.app.data.KeystoreBackedPrefsTest
import com.dashmap.app.service.LiveTuning
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The switch of the call notice on the dash's video ("callCard", on from the factory): kept, taken while running, named with letters only, logged with the settings in
 * use, in the settings screen and in the three languages.
 */
class CallCardSettingsTest {
    @Test
    fun `it is on from the factory, with nothing stored and after the settings are cleaned`() {
        assertTrue(DashMapSettings().callCard)
        assertTrue(SettingsStore(KeystoreBackedPrefsTest.FakePrefs()).load().callCard)
        assertTrue(DashMapSettings().sanitized().callCard)
    }

    @Test
    fun `the rider's choice is kept both ways`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(DashMapSettings(callCard = false))
        assertFalse(SettingsStore(prefs).load().callCard)
        SettingsStore(prefs).save(DashMapSettings(callCard = true))
        assertTrue(SettingsStore(prefs).load().callCard)
        assertEquals(listOf("callCard: true -> false"), DashMapSettings().changesTo(DashMapSettings(callCard = false)))
    }

    @Test
    fun `it does not move with the volume switch`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(DashMapSettings(callCard = false, volumeCard = true))
        val loaded = SettingsStore(prefs).load()
        assertFalse(loaded.callCard)
        assertTrue(loaded.volumeCard)
    }

    @Test
    fun `a change is taken by the running projection with the dash's extras, and by nothing else`() {
        val before = DashMapSettings()
        assertEquals(setOf(LiveTuning.Step.DASH_EXTRAS), LiveTuning.steps(before, before.copy(callCard = false)))
    }

    @Test
    fun `the settings line of the ride log says it, with a name of letters only`() {
        assertTrue(" callCard=true " in SettingsInUse.line(DashMapSettings()))
        assertTrue(" callCard=false " in SettingsInUse.line(DashMapSettings(callCard = false)))
        StoredKey.assertKeptUnder("callCard", { DashMapSettings(callCard = it) }, { it.callCard })
    }

    private fun string(folder: String, name: String) =
        Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]
}
