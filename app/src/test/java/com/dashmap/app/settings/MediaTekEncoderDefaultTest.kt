package com.dashmap.app.settings

import com.dashmap.app.dash.video.EncoderReport
import com.dashmap.app.dash.video.VideoEncoder
import com.dashmap.app.data.KeystoreBackedPrefsTest.FakePrefs
import com.dashmap.app.stream.VideoLoop
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The video encoder's default by the phone's processor (since 03/12/2026): Android's software encoder on a MediaTek phone, the phone's own on any other, only while
 * the rider never chose one. The detection ([MediaTekPhone.isMediaTek]), the default per phone, the choice that is kept, the files of the builds before it, and the words of the ride log.
 */
class MediaTekEncoderDefaultTest {
    private fun store(prefs: FakePrefs, mediaTek: Boolean) = SettingsStore(prefs, lockListed = { false }, mediaTek = { mediaTek })

    @Test
    fun `the system's own word names the processor, whatever the case, and is enough alone`() {
        for (soc in listOf("Mediatek", "MediaTek", "MEDIATEK", "mediatek", "MTK", "mtk", " MediaTek ", "MediaTek Inc.", "MTK6893")) assertTrue(soc, MediaTekPhone.isMediaTek(soc, emptyList()))
        for (soc in listOf("QTI", "Qualcomm", "Samsung", "Google", "Unisoc", "HiSilicon", "", "unknown", null)) assertFalse("$soc", MediaTekPhone.isMediaTek(soc, emptyList()))
        assertFalse("`mtk` only counts at the start", MediaTekPhone.isMediaTek("Xmtk", emptyList()))
        // A MediaTek word is not overruled by the codecs' names.
        assertTrue(MediaTekPhone.isMediaTek("Mediatek", listOf("c2.qti.avc.encoder")))
    }

    @Test
    fun `any AVC encoder the phone lists that is a MediaTek one tells, whatever the system says and wherever it is in the list`() {
        for (soc in listOf(null, "", "   ", "unknown", "UNKNOWN", "Samsung", "QTI")) {
            assertTrue("soc=$soc", MediaTekPhone.isMediaTek(soc, listOf("c2.mtk.avc.encoder")))
            assertTrue("soc=$soc", MediaTekPhone.isMediaTek(soc, listOf("OMX.MTK.VIDEO.ENCODER.AVC")))
            assertTrue("soc=$soc, any case", MediaTekPhone.isMediaTek(soc, listOf("C2.MTK.AVC.ENCODER")))
            assertTrue("soc=$soc, any case", MediaTekPhone.isMediaTek(soc, listOf("omx.mtk.video.encoder.avc")))
            assertTrue("soc=$soc, not the first of the list", MediaTekPhone.isMediaTek(soc, listOf("c2.android.avc.encoder", "OMX.google.h264.encoder", "c2.mtk.avc.encoder")))
            for (name in listOf("c2.qti.avc.encoder", "OMX.qcom.video.encoder.avc", "c2.exynos.h264.encoder", "c2.android.avc.encoder", "OMX.google.h264.encoder", "")) {
                assertFalse("soc=$soc name=$name", MediaTekPhone.isMediaTek(null, listOf(name)))
            }
        }
        assertFalse("a name that only mentions it later is no MediaTek's", MediaTekPhone.isMediaTek(null, listOf("c2.vendor.mtk.avc.encoder")))
        assertFalse("nothing known is not MediaTek", MediaTekPhone.isMediaTek(null, emptyList()))
        assertFalse("a Qualcomm phone lists no MediaTek encoder", MediaTekPhone.isMediaTek("QTI", listOf("c2.qti.avc.encoder", "c2.android.avc.encoder", "OMX.qcom.video.encoder.avc")))
    }

    @Test
    fun `the phone's list gives every AVC encoder, in order, and only those, and the system's list is read once per process with a failure meaning not MediaTek`() {
        fun codec(name: String, encoder: Boolean, vararg types: String) = MediaTekPhone.CodecEntry(name, encoder, types.toList())
        val list = listOf(
            codec("c2.android.avc.decoder", false, "video/avc"),
            codec("c2.android.avc.encoder", true, "video/avc"),
            codec("c2.android.hevc.encoder", true, "video/hevc"),
            codec("OMX.google.aac.encoder", true, "audio/mp4a-latm"),
            codec("c2.mtk.avc.encoder", true, "video/AVC", "video/mp4v-es"),
            codec("c2.mtk.hevc.encoder", true, "video/hevc"),
        )
        assertEquals(listOf("c2.android.avc.encoder", "c2.mtk.avc.encoder"), MediaTekPhone.avcEncoderNames(list))
        assertEquals(emptyList<String>(), MediaTekPhone.avcEncoderNames(emptyList()))
        // The first AVC encoder is not a MediaTek one, the second is: the phone is MediaTek (the case of a list that puts Android's or a vendor's encoder first).
        assertTrue(MediaTekPhone.isMediaTek(null, MediaTekPhone.avcEncoderNames(list)))
        assertFalse(MediaTekPhone.isMediaTek(null, MediaTekPhone.avcEncoderNames(list.filter { "mtk" !in it.name })))
        val phone = File("src/main/java/com/dashmap/app/settings/MediaTekPhone.kt").readText()
        assertTrue("val current: Boolean by lazy {" in phone && "runCatching {" in phone && ".getOrDefault(false)" in phone)
        assertTrue("socNamesMediaTek(soc) || mediaTekEncoder(avcEncoders())" in phone)
    }

    @Test
    fun `the default of the encoder is the software one on a MediaTek phone and the phone's own on any other`() {
        assertEquals(VideoEncoder.SOFTWARE, MediaTekPhone.encoderDefault(true))
        assertEquals(VideoEncoder.PHONE, MediaTekPhone.encoderDefault(false))
        assertEquals("the class itself stays the phone's own", VideoEncoder.PHONE, DashMapSettings().videoEncoder)
    }

    @Test
    fun `on a new install the store reads the default of the phone, and says it is the default only on a MediaTek one`() {
        val fresh = FakePrefs()
        val mtk = store(fresh, mediaTek = true).load()
        assertFalse("a load of a new install writes no mark of the rule: only its first save does", "video_encoder_default_0_4_1" in fresh.map || "video_encoder_chosen" in fresh.map)
        assertEquals(VideoEncoder.SOFTWARE, mtk.videoEncoder)
        assertTrue(mtk.videoEncoderMediaTekDefault)
        val other = store(FakePrefs(), mediaTek = false).load()
        assertEquals(VideoEncoder.PHONE, other.videoEncoder)
        assertFalse(other.videoEncoderMediaTekDefault)
    }

    @Test
    fun `saving something else on a MediaTek phone does not turn the default into a choice, and it keeps being the default`() {
        val prefs = FakePrefs()
        val first = store(prefs, true).load()
        store(prefs, true).save(first.copy(density = 200))
        assertEquals("the key is written like every key", "SOFTWARE", prefs.map["video_encoder"])
        assertEquals(false, prefs.map["video_encoder_chosen"])
        // The next load, and the next save, still read the default.
        val again = store(prefs, true).load()
        assertEquals(200, again.density)
        assertEquals(VideoEncoder.SOFTWARE, again.videoEncoder)
        assertTrue(again.videoEncoderMediaTekDefault)
        // The same file on a phone that is not MediaTek (a restored backup, a new phone): the default of that phone, not the stored name.
        assertEquals(VideoEncoder.PHONE, store(prefs, false).load().videoEncoder)
    }

    @Test
    fun `a choice of the rider is kept, either way, on either kind of phone, including the phone's own chosen on purpose`() {
        // MediaTek, the rider goes back to the phone's own.
        val mtkPhone = FakePrefs()
        val loaded = store(mtkPhone, true).load()
        store(mtkPhone, true).save(loaded.copy(videoEncoder = VideoEncoder.PHONE, videoEncoderMediaTekDefault = false))
        assertEquals(true, mtkPhone.map["video_encoder_chosen"])
        val back = store(mtkPhone, true).load()
        assertEquals(VideoEncoder.PHONE, back.videoEncoder)
        assertFalse(back.videoEncoderMediaTekDefault)
        // And a later save of something else does not take it back.
        store(mtkPhone, true).save(back.copy(density = 190))
        assertEquals(VideoEncoder.PHONE, store(mtkPhone, true).load().videoEncoder)
        // Another phone, the rider asks for the software one, then for the phone's own again.
        val other = FakePrefs()
        store(other, false).save(store(other, false).load().copy(videoEncoder = VideoEncoder.SOFTWARE))
        assertEquals(VideoEncoder.SOFTWARE, store(other, false).load().videoEncoder)
        assertFalse(store(other, false).load().videoEncoderMediaTekDefault)
        store(other, false).save(store(other, false).load().copy(videoEncoder = VideoEncoder.PHONE))
        assertEquals(VideoEncoder.PHONE, store(other, false).load().videoEncoder)
        // MediaTek, the settings come back unchanged (the default still marked as the default): nothing was chosen, the default goes on being the default.
        val same = FakePrefs()
        store(same, true).save(store(same, true).load())
        assertEquals(false, same.map["video_encoder_chosen"])
    }

    @Test
    fun `on a MediaTek phone, tapping Software when it is already in force by the default is a choice, and stays one on any phone`() {
        // The screen takes the mark of the default away with the tap (videoEncoderMediaTekDefault = false): the same encoder, but now the rider's.
        val prefs = FakePrefs()
        val loaded = store(prefs, true).load()
        assertEquals(VideoEncoder.SOFTWARE, loaded.videoEncoder)
        assertTrue(loaded.videoEncoderMediaTekDefault)
        store(prefs, true).save(loaded.copy(videoEncoder = VideoEncoder.SOFTWARE, videoEncoderMediaTekDefault = false))
        assertEquals(true, prefs.map["video_encoder_chosen"])
        val back = store(prefs, true).load()
        assertEquals(VideoEncoder.SOFTWARE, back.videoEncoder)
        assertFalse("no longer said to be the default", back.videoEncoderMediaTekDefault)
        assertFalse(SettingsInUse.line(back), "(default: MediaTek)" in SettingsInUse.line(back))
        // The same file on a phone that is not MediaTek (a restored backup): the choice is respected there.
        assertEquals(VideoEncoder.SOFTWARE, store(prefs, false).load().videoEncoder)
        // A save that only repeats the default (the mark still there) writes no choice, as before.
        val untouched = FakePrefs()
        store(untouched, true).save(store(untouched, true).load().copy(density = 190))
        assertEquals(false, untouched.map["video_encoder_chosen"])
    }

    @Test
    fun `a file of a build before the rule keeps a software encoder, which could only be a choice, and reads the default for the phone's own that every save wrote`() {
        fun old(encoder: String?) = FakePrefs().also { p ->
            val edit = p.edit()
            edit.putInt("density", 200)
            if (encoder != null) edit.putString("video_encoder", encoder)
            edit.apply()
        }
        // The pilot who chose Software: it stays Software, on MediaTek or not, and it is a choice from then on.
        for (mediaTek in listOf(true, false)) {
            val chosen = old("SOFTWARE")
            val read = store(chosen, mediaTek).load()
            assertEquals(VideoEncoder.SOFTWARE, read.videoEncoder)
            assertFalse(read.videoEncoderMediaTekDefault)
            assertEquals(true, chosen.map["video_encoder_chosen"])
            assertEquals(true, chosen.map["video_encoder_default_0_4_1"])
            store(chosen, mediaTek).save(read)
            assertEquals(VideoEncoder.SOFTWARE, store(chosen, mediaTek).load().videoEncoder)
        }
        // A phone that is not MediaTek with the PHONE every save wrote (or no key at all): the phone's own, as always.
        for (stored in listOf("PHONE", null, "NO_SUCH_ENCODER")) {
            val read = store(old(stored), mediaTek = false).load()
            assertEquals(stored, VideoEncoder.PHONE, read.videoEncoder)
            assertFalse(read.videoEncoderMediaTekDefault)
        }
        // A MediaTek phone with the PHONE that every save wrote, never chosen: it gets the default, once, and then keeps what the rider does.
        val never = old("PHONE")
        val read = store(never, true).load()
        assertEquals(VideoEncoder.SOFTWARE, read.videoEncoder)
        assertTrue(read.videoEncoderMediaTekDefault)
        assertNull("no choice written", never.map["video_encoder_chosen"])
        store(never, true).save(read.copy(videoEncoder = VideoEncoder.PHONE, videoEncoderMediaTekDefault = false))
        assertEquals(VideoEncoder.PHONE, store(never, true).load().videoEncoder)
    }

    @Test
    fun `the default written by a save is not taken for a choice by the migration at the next load`() {
        // The default SOFTWARE of a MediaTek phone lands in the file with every save; the mark of the rule is there too, so the migration does not run again and call it a choice.
        val prefs = FakePrefs().also { it.edit().putInt("density", 200).apply() }
        val read = store(prefs, true).load()
        store(prefs, true).save(read)
        assertEquals("SOFTWARE", prefs.map["video_encoder"])
        assertEquals(false, prefs.map["video_encoder_chosen"])
        assertEquals(VideoEncoder.PHONE, store(prefs, false).load().videoEncoder)
    }

    @Test
    fun `the ride log's settings line says the encoder came from the default, and never when it was chosen or the phone is not MediaTek`() {
        val mtk = store(FakePrefs(), true).load()
        assertTrue(SettingsInUse.line(mtk), "videoEncoder=SOFTWARE (default: MediaTek) " in SettingsInUse.line(mtk))
        assertTrue("videoEncoder=PHONE answerCalls=" in SettingsInUse.line(store(FakePrefs(), false).load()))
        assertTrue("videoEncoder=SOFTWARE answerCalls=" in SettingsInUse.line(DashMapSettings(videoEncoder = VideoEncoder.SOFTWARE)))
        assertEquals("MediaTek", MediaTekPhone.DEFAULT_NOTE.substringAfter("default: "))
        // The rider's change says only the encoder, not the fact.
        assertEquals(listOf("videoEncoder: SOFTWARE -> PHONE"), mtk.changesTo(mtk.copy(videoEncoder = VideoEncoder.PHONE, videoEncoderMediaTekDefault = false)))
        assertEquals(emptyList<String>(), mtk.changesTo(mtk.copy(videoEncoderMediaTekDefault = false)))
        assertTrue("videoEncoderMediaTekDefault" in SettingsInUse.NOT_LOGGED)
    }

    @Test
    fun `the line of the encoder in use says it too, after any note it already had, and the stream carries the fact`() {
        assertEquals("default: MediaTek", MediaTekPhone.withDefaultNote(null, true))
        assertEquals("software encoder asked: c2.android.avc.encoder first; default: MediaTek", MediaTekPhone.withDefaultNote("software encoder asked: c2.android.avc.encoder first", true))
        assertNull(MediaTekPhone.withDefaultNote(null, false))
        assertEquals("a note alone is as it was", "n", MediaTekPhone.withDefaultNote("n", false))
        assertEquals(
            "encoder in use: asked=SOFTWARE name=c2.android.avc.encoder kind=sw rate=CBR -> CBR; default: MediaTek",
            EncoderReport.pickLine(VideoEncoder.SOFTWARE, "c2.android.avc.encoder", hardware = false, rateSent = "CBR -> CBR", note = MediaTekPhone.withDefaultNote(null, true)),
        )
        assertTrue(VideoLoop.Settings().withRider(store(FakePrefs(), true).load()).videoEncoderMediaTekDefault)
        assertFalse(VideoLoop.Settings().withRider(store(FakePrefs(), false).load()).videoEncoderMediaTekDefault)
        val loop = File("src/main/java/com/dashmap/app/stream/VideoLoop.kt").readText()
        assertTrue("created.preferenceIsMediaTekDefault = settings.videoEncoderMediaTekDefault" in loop)
        assertTrue("a fallback to the phone's own is no longer the default", "settings.copy(videoEncoder = next, videoEncoderMediaTekDefault = false)" in loop)
        val dash = File("src/main/java/com/dashmap/app/dash/video/DashEncoder.kt").readText()
        assertTrue("MediaTekPhone.withDefaultNote(pick.note, preferenceIsMediaTekDefault)" in dash)
    }

    private fun string(folder: String, name: String) =
        Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]
}
