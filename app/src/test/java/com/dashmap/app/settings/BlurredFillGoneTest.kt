package com.dashmap.app.settings

import com.dashmap.app.data.KeystoreBackedPrefsTest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The switch "Fundo desfocado nas bordas" went on 20/11/2026 (the rider found it ugly): the setting, the row, the texts, the live step and the whole drawing
 * path (the small copy, the blur shader, the framebuffer) are gone, and the border the fit leaves is black as it was. A phone that saved the switch on keeps
 * its old key in the file: it is ignored on load, goes at the next save, and nothing else the phone saved is lost.
 */
class BlurredFillGoneTest {
    private fun text(path: String) = File("src/main/java/com/dashmap/app/$path").readText()

    @Test
    fun `the settings have no such field and the line of the settings in use does not say it`() {
        assertFalse("blurredFill" in DashMapSettings::class.java.declaredFields.map { it.name })
        assertFalse("blurredFill" in SettingsInUse.LOGGED)
        assertFalse("blurredFill" in SettingsInUse.line(DashMapSettings()))
    }

    @Test
    fun `an old value saved as on is ignored on load, does not break it, and changes nothing else`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        val other = DashMapSettings.DENSITIES.first { it != DashMapSettings().density }
        SettingsStore(prefs).save(DashMapSettings(density = other))
        val before = SettingsStore(prefs).load()
        prefs.edit().putBoolean("blurred_fill", true).apply()
        val loaded = SettingsStore(prefs).load()
        assertEquals("the same settings as without the old key", before, loaded)
        assertEquals(other, loaded.density)
        assertTrue("the mask, on by default, is not turned off by the old key", loaded.dashMask)
        assertEquals("nothing of it is in what the app uses", loaded, loaded.sanitized())
        assertTrue("the old key lies in the file until the next save", prefs.contains("blurred_fill"))
        SettingsStore(prefs).save(loaded)
        assertFalse("and the save lets it go", prefs.contains("blurred_fill"))
        assertEquals(loaded, SettingsStore(prefs).load())
    }
}
