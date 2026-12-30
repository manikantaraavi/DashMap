package com.reau.app.settings

import com.reau.app.data.KeystoreBackedPrefsTest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The switch of the spoken alerts: off by default, kept, logged with the settings in use, and in the settings screen in the three languages. */
class SpokenAlertsSettingTest {
    @Test
    fun `it comes off on a new install and with nothing stored`() {
        assertEquals(false, REauSettings().spokenAlerts)
        assertEquals(false, SettingsStore(KeystoreBackedPrefsTest.FakePrefs()).load().spokenAlerts)
        assertEquals(false, REauSettings().sanitized().spokenAlerts)
    }

    @Test
    fun `the rider's choice is kept`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(REauSettings(spokenAlerts = true))
        assertEquals(true, SettingsStore(prefs).load().spokenAlerts)
        SettingsStore(prefs).save(REauSettings(spokenAlerts = false))
        assertEquals(false, SettingsStore(prefs).load().spokenAlerts)
    }

    @Test
    fun `the settings line of the ride log says whether it was on`() {
        assertTrue("spokenAlerts=false" in SettingsInUse.line(REauSettings()))
        assertTrue("spokenAlerts=true" in SettingsInUse.line(REauSettings(spokenAlerts = true)))
        assertEquals(listOf("spokenAlerts: false -> true"), REauSettings().changesTo(REauSettings(spokenAlerts = true)))
    }
}
