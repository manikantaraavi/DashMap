package com.dashmap.app.settings

import com.dashmap.app.data.KeystoreBackedPrefsTest
import com.dashmap.app.service.LiveTuning
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * From 03/12/2026 (the owner's decision) an experiment of the debug build only: the row is in the section "Experimental" ([com.dashmap.app.ui.ExperimentalGroup]) and a release neither shows it
 * nor resumes by itself ([DashMapSettings.resumeAfterKillInUse]); on by default in a debug build.
 *
 * The switch "Retomar sozinho" (before 28/11/2026 "Retomar se o sistema fechar o DashMap": shortened to fit beside the chip) ([DashMapSettings.resumeAfterKill]), plan 34 item 4: on by default, kept on its own key, in the ride log's settings line,
 * read by the service when the system restarts it (nothing to restart for a change), on the settings screen in the four languages. What it does is
 * [com.dashmap.app.service.ProjectionResumeTest]'s.
 */
class ResumeAfterKillSettingTest {
    private val off = DashMapSettings(resumeAfterKill = false)

    @Test
    fun `it is on by default, on a new install, with nothing stored and after sanitizing`() {
        assertTrue(DashMapSettings().resumeAfterKill)
        assertTrue(SettingsStore(KeystoreBackedPrefsTest.FakePrefs()).load().resumeAfterKill)
        assertTrue(DashMapSettings().sanitized().resumeAfterKill)
        assertFalse("sanitizing does not take the rider's choice away", off.sanitized().resumeAfterKill)
    }

    @Test
    fun `a phone that stored the other settings but never this one reads it on`() {
        val older = KeystoreBackedPrefsTest.FakePrefs().also { it.edit().putInt("density", 200).putInt("no_dash_stop_minutes", 10).apply() }
        assertTrue(SettingsStore(older).load().resumeAfterKill)
    }

    @Test
    fun `the choice is stored under its own key and read back, on and off`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(off)
        assertEquals(false, prefs.map["resume_after_kill"])
        assertFalse(SettingsStore(prefs).load().resumeAfterKill)
        SettingsStore(prefs).save(DashMapSettings())
        assertEquals(true, prefs.map["resume_after_kill"])
        assertTrue(SettingsStore(prefs).load().resumeAfterKill)
    }

    @Test
    fun `a file that holds the key off is read off, whatever the other settings`() {
        val stored = KeystoreBackedPrefsTest.FakePrefs()
        stored.edit().putInt("density", 200).putBoolean("resume_after_kill", false).apply()
        assertFalse(SettingsStore(stored).load().resumeAfterKill)
    }

    @Test
    fun `the ride log's settings line says it, and a change of it is told`() {
        assertTrue("resumeAfterKill=true" in SettingsInUse.line(DashMapSettings()))
        assertTrue("resumeAfterKill=false" in SettingsInUse.line(off))
        assertEquals(listOf("resumeAfterKill: true -> false"), DashMapSettings().changesTo(off))
        assertTrue("resumeAfterKill" in SettingsInUse.LOGGED)
    }

    @Test
    fun `a change of it restarts nothing, the service reads it when the system restarts it`() {
        assertEquals(emptySet<LiveTuning.Step>(), LiveTuning.steps(DashMapSettings(), off))
        assertEquals(emptySet<LiveTuning.Step>(), LiveTuning.steps(off, DashMapSettings()))
    }

    @Test
    fun `its comment says on by default, as the code does`() {
        val source = File("src/main/java/com/dashmap/app/settings/DashMapSettings.kt").readText()
        val doc = source.substringBefore("val resumeAfterKill: Boolean = true,").substringAfterLast("/**")
        assertTrue(doc, "On by default" in doc)
    }

    @Test
    fun `a release never resumes by itself, whatever is stored, and a debug build follows the choice`() {
        assertTrue(DashMapSettings().resumeAfterKillInUse(debugBuild = true))
        assertFalse(off.resumeAfterKillInUse(debugBuild = true))
        assertFalse("on by default, a release still does not", DashMapSettings().resumeAfterKillInUse(debugBuild = false))
        assertFalse(DashMapSettings(resumeAfterKill = true).resumeAfterKillInUse(debugBuild = false))
        assertFalse("what a release stores, reads and logs is off", DashMapSettings().sanitized(debugBuild = false).resumeAfterKill)
        assertTrue(DashMapSettings().sanitized(debugBuild = true).resumeAfterKill)
        assertTrue("resumeAfterKill=false" in SettingsInUse.line(DashMapSettings().sanitized(debugBuild = false)))
        val stored = KeystoreBackedPrefsTest.FakePrefs().also { it.edit().putBoolean("resume_after_kill", true).apply() }
        assertTrue("the stored value is still read as it is", SettingsStore(stored).load().resumeAfterKill)
        assertFalse(SettingsStore(stored).load().resumeAfterKillInUse(debugBuild = false))
        // The service decides with the question of the build, never with the stored field alone.
        val service = File("src/main/java/com/dashmap/app/service/ProjectionService.kt").readText()
        assertFalse(".resumeAfterKill\n" in service || ".resumeAfterKill)" in service || ".resumeAfterKill " in service)
        assertEquals(2, Regex("""load\(\)\.resumeAfterKillInUse\(\)""").findAll(service).count())
    }
}
