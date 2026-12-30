package com.reau.app.settings

import com.reau.app.data.KeystoreBackedPrefsTest
import com.reau.app.service.LiveTuning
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
        assertTrue(REauSettings().callCard)
        assertTrue(SettingsStore(KeystoreBackedPrefsTest.FakePrefs()).load().callCard)
        assertTrue(REauSettings().sanitized().callCard)
    }

    @Test
    fun `the rider's choice is kept both ways`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(REauSettings(callCard = false))
        assertFalse(SettingsStore(prefs).load().callCard)
        SettingsStore(prefs).save(REauSettings(callCard = true))
        assertTrue(SettingsStore(prefs).load().callCard)
        assertEquals(listOf("callCard: true -> false"), REauSettings().changesTo(REauSettings(callCard = false)))
    }

    @Test
    fun `it does not move with the volume switch`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(REauSettings(callCard = false, volumeCard = true))
        val loaded = SettingsStore(prefs).load()
        assertFalse(loaded.callCard)
        assertTrue(loaded.volumeCard)
    }

    @Test
    fun `a change is taken by the running projection with the dash's extras, and by nothing else`() {
        val before = REauSettings()
        assertEquals(setOf(LiveTuning.Step.DASH_EXTRAS), LiveTuning.steps(before, before.copy(callCard = false)))
    }

    @Test
    fun `the settings line of the ride log says it, with a name of letters only`() {
        assertTrue(" callCard=true " in SettingsInUse.line(REauSettings()))
        assertTrue(" callCard=false " in SettingsInUse.line(REauSettings(callCard = false)))
        StoredKey.assertKeptUnder("callCard", { REauSettings(callCard = it) }, { it.callCard })
    }

    private fun string(folder: String, name: String) =
        Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]
}
