package com.dashmap.app.data

import com.dashmap.app.service.Projection
import com.dashmap.app.ui.BatteryUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The rule of [SystemClosedRide] is tested in SystemClosedRideTest; where the opening asks it, where the activity keeps and hands it to the screen, and the card
 * and the guide it points to need a Context, the activity and the composables, so those lines are read from the source, as the other "...IsWired" tests do.
 */
class SystemClosedRideIsWiredTest {
    private val main = File("src/main/java/com/dashmap/app")
    private val res = File("src/main/res")

    private fun source(path: String) = File(main, path).readText()

    private fun String.between(start: String, end: String): String {
        assertTrue("the anchor is gone: $start", contains(start))
        val rest = substringAfter(start)
        assertTrue("the end anchor is gone after '$start': $end", rest.contains(end))
        return rest.substringBefore(end)
    }

    @Test
    fun `the exit history read at the opening hands the exits to the rule, inside a runCatching`() {
        val report = source("data/ExitHistory.kt").between("fun reportPrevious(", "\n    /**")
        assertTrue(report, "runCatching { SystemClosedRide.note(context, byExit.keys.toList(), System.currentTimeMillis(), projecting) }" in report)
        // The same call that tells the `exit` lines, at the app's opening and at a projection's start (ExitLineAtOpeningIsWiredTest).
        assertTrue(source("DashMapApp.kt").contains("com.dashmap.app.data.ExitHistory.reportPrevious(this)"))
        assertTrue(source("service/ProjectionService.kt").contains("ExitHistory.reportPrevious(this@ProjectionService)"))
    }

    @Test
    fun `the exit history asks whether the projection was on from what the process told, or else from the projection's mark`() {
        val report = source("data/ExitHistory.kt").between("fun reportPrevious(", "\n    /**")
        assertTrue(report, "val mark = runCatching { com.dashmap.app.service.ProjectionResumeBook.open(context).read() }.getOrNull()" in report)
        assertTrue(report, "SystemClosedRide.projectionWasOn(exit.stateSummary, exit.timestampMs, mark)" in report)
        assertTrue(report, "LockModeNotice.cleaned(" !in report)
    }

    @Test
    fun `noting an exit asks the rule, keeps the time, tells the screen and writes one line in the ride log`() {
        val note = source("data/SystemClosedRide.kt").between("fun note(", "fun dismiss(context: Context)")
        assertTrue(note, "val exit = pick(exits, book.toldUpTo(), nowMs, projectionOn) ?: return" in note)
        assertTrue(note, "if (!book.note(exit.timestampMs)) return" in note)
        assertTrue(note, "told.value = book.pendingAt()" in note)
        assertTrue(note, "runCatching {" in note && "RideDiagnostics.log(\"ui\", logLine(exit, at))" in note)
        assertTrue(note.indexOf("if (!book.note(") < note.indexOf("RideDiagnostics.log"))
    }

    @Test
    fun `the ride log line says when, why, and that the rider is told, with nothing of the phone`() {
        val exit = PastExit(1_000L, "com.dashmap.app", 7, 13, 0, 125, 0, 0, "[UNKNOWN] o-kill(6)")
        val line = SystemClosedRide.logLine(exit, "08:38")
        assertEquals("the system closed DashMap during the last projection (at 08:38, reason other (13)): the rider is told", line)
        assertFalse("no pid, no process name, no description of the maker", Regex("""pid|com\.dashmap|o-kill""").containsMatchIn(line))
    }

    @Test
    fun `dismissing writes the book and clears the flow under the same lock as the load`() {
        val file = source("data/SystemClosedRide.kt")
        val dismiss = file.between("fun dismiss(context: Context) {", "\n    }\n")
        assertTrue(dismiss, "synchronized(told) {" in dismiss)
        assertTrue(dismiss, dismiss.indexOf("Book.open(context).dismiss()") in dismiss.indexOf("synchronized(told) {")..dismiss.indexOf("told.value = null"))
        val load = file.between("fun load(context: Context) {", "\n    }\n")
        assertTrue("the load takes the same lock", "synchronized(told) { told.value = book.pendingAt() }" in load)
    }
}
