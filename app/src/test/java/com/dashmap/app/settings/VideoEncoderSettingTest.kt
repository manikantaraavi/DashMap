package com.dashmap.app.settings

import com.dashmap.app.dash.video.VideoEncoder
import com.dashmap.app.data.KeystoreBackedPrefsTest
import com.dashmap.app.service.LiveTuning
import com.dashmap.app.stream.VideoLoop
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The choice "Codificador de vídeo" ([DashMapSettings.videoEncoder]), a test of the encoder from 26/11/2026 and, since 03/12/2026 (the owner's decision), a setting of every build under
 * the lock mode, no longer experimental: the phone's own by default, kept on its own key, in the ride log's settings line, read when the video opens (nothing to restart for a
 * change), on the settings screen in the four languages. What each choice does to the
 * encoders is [com.dashmap.app.dash.video.VideoEncoderChoiceTest]'s.
 */
class VideoEncoderSettingTest {
    private val software = DashMapSettings(videoEncoder = VideoEncoder.SOFTWARE)

    @Test
    fun `it is the phone's own by default, on a new install, with nothing stored and after sanitizing`() {
        assertEquals(VideoEncoder.PHONE, DashMapSettings().videoEncoder)
        assertEquals(VideoEncoder.PHONE, SettingsStore(KeystoreBackedPrefsTest.FakePrefs()).load().videoEncoder)
        assertEquals(VideoEncoder.PHONE, DashMapSettings().sanitized().videoEncoder)
        assertEquals("sanitizing does not take the rider's choice away", VideoEncoder.SOFTWARE, software.sanitized().videoEncoder)
    }

    @Test
    fun `the choice is stored under its own key by name and read back, both ways`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(software)
        assertEquals("SOFTWARE", prefs.map["video_encoder"])
        assertEquals(VideoEncoder.SOFTWARE, SettingsStore(prefs).load().videoEncoder)
        SettingsStore(prefs).save(DashMapSettings())
        assertEquals("PHONE", prefs.map["video_encoder"])
        assertEquals(VideoEncoder.PHONE, SettingsStore(prefs).load().videoEncoder)
    }

    @Test
    fun `a phone that stored the other settings but never this one, or a name that is no encoder, reads the phone's own`() {
        val older = KeystoreBackedPrefsTest.FakePrefs().also { it.edit().putInt("density", 200).putBoolean("pace_packets", false).apply() }
        assertEquals(VideoEncoder.PHONE, SettingsStore(older).load().videoEncoder)
        val odd = KeystoreBackedPrefsTest.FakePrefs().also { it.edit().putString("video_encoder", "HARDWARE_PLUS").apply() }
        assertEquals(VideoEncoder.PHONE, SettingsStore(odd).load().videoEncoder)
    }

    @Test
    fun `it does not touch the key of the other choices`() {
        val prefs = KeystoreBackedPrefsTest.FakePrefs()
        SettingsStore(prefs).save(software)
        assertEquals(true, prefs.map["resume_after_kill"])
    }

    @Test
    fun `the ride log's settings line says it, and a change of it is told`() {
        assertTrue("videoEncoder=PHONE" in SettingsInUse.line(DashMapSettings()))
        assertTrue("videoEncoder=SOFTWARE" in SettingsInUse.line(software))
        assertEquals(listOf("videoEncoder: PHONE -> SOFTWARE"), DashMapSettings().changesTo(software))
        assertTrue("videoEncoder" in SettingsInUse.LOGGED)
    }

    @Test
    fun `a change of it restarts nothing, the stream reads it when it opens`() {
        assertEquals(emptySet<LiveTuning.Step>(), LiveTuning.steps(DashMapSettings(), software))
        assertEquals(emptySet<LiveTuning.Step>(), LiveTuning.steps(software, DashMapSettings()))
    }

    @Test
    fun `a stream started with the rider's settings takes the choice to its encoder`() {
        assertEquals(VideoEncoder.PHONE, VideoLoop.Settings().videoEncoder)
        assertEquals(VideoEncoder.PHONE, VideoLoop.Settings().withRider(DashMapSettings()).videoEncoder)
        assertEquals(VideoEncoder.SOFTWARE, VideoLoop.Settings().withRider(software).videoEncoder)
        assertEquals("only the encoder changes: the pace, the ceiling and the picture are the same", VideoLoop.Settings().withRider(DashMapSettings()).copy(videoEncoder = VideoEncoder.SOFTWARE), VideoLoop.Settings().withRider(software))
    }

    @Test
    fun `in every build the rider's choice is the encoder in force, all the way to the stream, a release as a debug build`() {
        // The owner's decision of 03/12/2026: no longer a tool of the dev build. What a release stores, reads, logs and builds the stream with is the rider's choice.
        assertEquals(VideoEncoder.SOFTWARE, software.sanitized(debugBuild = true).videoEncoder)
        assertEquals("a release keeps the choice too", VideoEncoder.SOFTWARE, software.sanitized(debugBuild = false).videoEncoder)
        assertEquals(VideoEncoder.PHONE, DashMapSettings().sanitized(debugBuild = false).videoEncoder)
        assertEquals(VideoEncoder.SOFTWARE, VideoLoop.Settings().withRider(software).videoEncoder)
        assertEquals("what the stream is built with: the settings a release hands it", VideoEncoder.SOFTWARE, VideoLoop.Settings().withRider(software.sanitized(debugBuild = false)).videoEncoder)
        assertTrue("videoEncoder=SOFTWARE" in SettingsInUse.line(software.sanitized(debugBuild = false)))
        val stored = KeystoreBackedPrefsTest.FakePrefs().also { it.edit().putString("video_encoder", "SOFTWARE").apply() }
        assertEquals(VideoEncoder.SOFTWARE, SettingsStore(stored).load().sanitized(debugBuild = false).videoEncoder)
        val loop = File("src/main/java/com/dashmap/app/stream/VideoLoop.kt").readText()
        assertTrue("the stream asks for the stored choice, with no question of the build", "videoEncoder = rider.videoEncoder," in loop && "videoEncoderInUse" !in loop)
        val source = File("src/main/java/com/dashmap/app/settings/DashMapSettings.kt").readText()
        assertFalse("no \"in use\" function for the encoder any more", "fun videoEncoderInUse" in source)
        assertEquals("only the encoder changes with the build: none", VideoLoop.Settings().withRider(DashMapSettings()), VideoLoop.Settings().withRider(DashMapSettings().sanitized(debugBuild = false)))
    }

    @Test
    fun `its comment says the phone's own by default and that it counts from the next stream`() {
        val source = File("src/main/java/com/dashmap/app/settings/DashMapSettings.kt").readText()
        val doc = source.substringBefore("val videoEncoder: VideoEncoder = VideoEncoder.PHONE,").substringAfterLast("/**")
        assertTrue(doc, "The phone's own by default" in doc)
        assertTrue(doc, "next stream" in doc)
    }

    private fun string(folder: String, name: String) =
        Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]
}
