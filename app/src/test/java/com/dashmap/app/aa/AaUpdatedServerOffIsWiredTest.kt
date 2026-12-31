package com.dashmap.app.aa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The rule of [AaUpdatedServerOff] is tested in AaUpdatedServerOffTest; where it is kept, read and shown needs a Context, the activity and the card, so those
 * lines are read from the source, as the other "...IsWired" tests do.
 */
class AaUpdatedServerOffIsWiredTest {
    private val main = File("src/main/java/com/dashmap/app")
    private val res = File("src/main/res")

    private fun String.between(start: String, end: String): String {
        assertTrue("the anchor is gone: $start", contains(start))
        val rest = substringAfter(start)
        assertTrue("the end anchor is gone after '$start': $end", rest.contains(end))
        return rest.substringBefore(end)
    }

    @Test
    fun `an accepted connection keeps the update time of Android Auto`() {
        val serve = File(main, "aa/AaReceiver.kt").readText().between("private fun serve(", "runSession(mine, socket)")
        assertTrue(serve, "AaUpdatedServerOff.markSeenOn(context)" in serve)
    }
}
