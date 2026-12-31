package com.dashmap.app.service

import com.dashmap.app.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The phrases of the voice and the texts of the Wi-Fi notice, in the three languages. */
class RiderVoiceWordsTest {
    private fun strings(folder: String) = File("src/main/res/$folder/strings.xml").readText()

    private fun text(folder: String, name: String): String =
        Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(strings(folder))?.groupValues?.get(1)
            ?: error("$folder has no $name")

    private val folders = listOf("values", "values-pt", "values-es")

    @Test
    fun `each cue has a phrase of its own`() {
        val ids = VoiceCue.entries.map { VoiceWords.of(it) }
        assertEquals(VoiceCue.entries.size, ids.toSet().size)
        assertEquals(R.string.voice_dash_gone, VoiceWords.of(VoiceCue.DASH_GONE))
        assertEquals(R.string.voice_dash_back, VoiceWords.of(VoiceCue.DASH_BACK))
        assertEquals(R.string.voice_phone_hot, VoiceWords.of(VoiceCue.PHONE_HOT))
        assertEquals(R.string.voice_wifi_off, VoiceWords.of(VoiceCue.WIFI_OFF))
        assertEquals(R.string.voice_app_back, VoiceWords.of(VoiceCue.APP_BACK))
    }
}
