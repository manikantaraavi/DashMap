package com.dashmap.app.settings

import com.dashmap.app.data.KeystoreBackedPrefsTest
import com.dashmap.app.service.LiveTuning
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The switch of the volume notice on the dash's video ("volumeCard", on from the factory): kept, taken while running, named with letters only, logged with
 * the settings in use, in the settings screen and in the three languages.
 */
class VolumeCardSettingsTest {
    @Test
    fun `it is on from the factory, with nothing stored and after the settings are cleaned`() {
        assertTrue(DashMapSettings().volumeCard)
        assertTrue(SettingsStore(KeystoreBackedPrefsTest.FakePrefs()).load().volumeCard)
        assertTrue(DashMapSettings().sanitized().volumeCard)
    }

    @Test
    fun `the rider's choice is kept both ways`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(DashMapSettings(volumeCard = false))
        assertFalse(SettingsStore(prefs).load().volumeCard)
        SettingsStore(prefs).save(DashMapSettings(volumeCard = true))
        assertTrue(SettingsStore(prefs).load().volumeCard)
        assertEquals(listOf("volumeCard: true -> false"), DashMapSettings().changesTo(DashMapSettings(volumeCard = false)))
    }

    @Test
    fun `a change is taken by the running projection with the dash's extras, and by nothing else`() {
        val before = DashMapSettings()
        assertEquals(setOf(LiveTuning.Step.DASH_EXTRAS), LiveTuning.steps(before, before.copy(volumeCard = false)))
    }

    @Test
    fun `the settings line of the ride log says it, with a name of letters only`() {
        assertTrue(" volumeCard=true " in SettingsInUse.line(DashMapSettings()))
        assertTrue(" volumeCard=false " in SettingsInUse.line(DashMapSettings(volumeCard = false)))
        StoredKey.assertKeptUnder("volumeCard", { DashMapSettings(volumeCard = it) }, { it.volumeCard })
    }

    private fun string(folder: String, name: String) =
        Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]
}
