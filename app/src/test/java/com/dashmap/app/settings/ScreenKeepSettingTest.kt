package com.dashmap.app.settings

import com.dashmap.app.data.KeystoreBackedPrefsTest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one switch "Modo de bloqueio do DashMap" (a test of the 0.3.96 build, official since 0.4.1): its default depends on the phone's maker since 0.4.1 (on for the makers
 * of the list, as these tests' phone is; LockModeDefaultTest has the other makers), kept under a key of its own (what the 0.3.9x builds saved of the three earlier
 * choices is never read), logged, and in the settings screen in the three languages.
 */
class ScreenKeepSettingTest {
    /** The store of a phone of the makers' list (a Xiaomi, a realme...), where the mode comes on from the factory. */
    @Suppress("TestFunctionName") // reads as the constructor it stands for
    private fun SettingsStore(prefs: android.content.SharedPreferences) = SettingsStore(prefs, lockListed = { true })

    private fun string(folder: String, name: String) =
        Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]

    @Test
    fun `the switch comes on on a new install and with nothing stored`() {
        assertTrue(SettingsStore(KeystoreBackedPrefsTest.FakePrefs()).load().lockMode)
        assertTrue("sanitizing does not take it away either", DashMapSettings(lockMode = true).sanitized().lockMode)
        assertFalse("sanitizing does not take the rider's choice away", DashMapSettings(lockMode = false).sanitized().lockMode)
    }

    @Test
    fun `a phone that stored the other settings reads it on, and one that stored it off from before 0_3_100 gets it on once`() {
        val older = KeystoreBackedPrefsTest.FakePrefs().also { it.edit().putInt("density", 200).putInt("no_dash_stop_minutes", 5).apply() }
        assertTrue(SettingsStore(older).load().lockMode)
        // Every save before 0.3.100 wrote every key, so an off stored by the 0.3.96-0.3.99 builds cannot be told from a deliberate one: it is turned on, once.
        val stored = KeystoreBackedPrefsTest.FakePrefs()
        stored.edit().putInt("density", 200).putBoolean("lock_mode_on", false).apply()
        assertTrue(SettingsStore(stored).load().lockMode)
        assertEquals("written, not only read", true, stored.map["lock_mode_on"])
        assertEquals(true, stored.map["lock_mode_on_0_3_100"])
    }

    @Test
    fun `after the one turning on the rider's off is kept, on every load and every save`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        prefs.edit().putInt("density", 200).putBoolean("lock_mode_on", false).apply()
        assertTrue(SettingsStore(prefs).load().lockMode)
        SettingsStore(prefs).save(DashMapSettings(lockMode = false))
        repeat(3) { assertFalse(SettingsStore(prefs).load().lockMode) }
        SettingsStore(prefs).save(DashMapSettings(lockMode = true))
        assertTrue(SettingsStore(prefs).load().lockMode)
    }

    @Test
    fun `a new install is not touched, and its first save carries the mark so its off is kept`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        assertTrue(SettingsStore(prefs).load().lockMode)
        assertTrue("nothing written by a load of nothing", prefs.map.isEmpty())
        SettingsStore(prefs).save(DashMapSettings(lockMode = false))
        assertEquals(true, prefs.map["lock_mode_on_0_3_100"])
        assertFalse(SettingsStore(prefs).load().lockMode)
    }

    @Test
    fun `the rider's choice is kept`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(DashMapSettings(lockMode = true))
        assertTrue(SettingsStore(prefs).load().lockMode)
        SettingsStore(prefs).save(DashMapSettings(lockMode = false))
        assertFalse(SettingsStore(prefs).load().lockMode)
    }

    @Test
    fun `what the 0_3_9x builds saved of the earlier choices never turns it on, whatever it was`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        for (key in listOf("screen_keep", "screen_keep_on", "screen_keep_lock_ui")) prefs.map[key] = true
        prefs.map["screen_keep_mode"] = "EVERY_60_S"
        prefs.map["lock_mode_on_0_3_100"] = true
        prefs.map["lock_mode_on"] = false
        assertFalse("the old trues do not hold it on over its own key", SettingsStore(prefs).load().lockMode)
        prefs.map["lock_mode_on"] = true
        assertTrue("only its own key does", SettingsStore(prefs).load().lockMode)
        val names = DashMapSettings::class.java.declaredFields.map { it.name }
        assertFalse("no field of the earlier choices is left", names.any { it.contains("screenKeep") })
    }

    @Test
    fun `the settings line of the ride log says the value and the change is said`() {
        assertTrue(" lockMode=true" in SettingsInUse.line(DashMapSettings(lockMode = true)))
        assertTrue("lockMode=false" in SettingsInUse.line(DashMapSettings(lockMode = false)))
        assertEquals(listOf("lockMode: true -> false"), DashMapSettings(lockMode = true).changesTo(DashMapSettings(lockMode = false)))
        assertTrue("lockMode" in SettingsInUse.LOGGED)
    }
}
