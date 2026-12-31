package com.dashmap.app.devtools

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The debug build's triggers (the warnings fired by hand, the faults injected) never exist in a release.
 * Held three ways: the real code is only in `src/debug` and the release source set has a stub that cannot arm anything; the code in `src/main` that
 * reaches them reads and nothing more; and nothing in `src/main` names what only the debug build has. (A release built from this tree was also
 * looked at for the debug strings: the report of the work says how.)
 */
class FaultInjectionAbsenceInReleaseTest {
    private val root = File("src")
    private fun text(path: String) = File(root, path).readText()
    private val debugDir = "debug/java/com/dashmap/app/devtools"
    private val releaseDir = "release/java/com/dashmap/app/devtools"

    private fun mainSources(): List<File> = File(root, "main").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    @Test
    fun `the release FaultInjection arms nothing and answers no`() {
        val stub = text("$releaseDir/FaultInjection.kt")
        val code = stub.lines().filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("/*") || it.trimStart().startsWith("//") }.joinToString("\n")
        assertFalse("a stub that holds state: $code", "var " in code || "val " in code || "Set<" in code || "RideDiagnostics" in code)
        assertFalse("a stub that can arm", "fun arm" in code || "fun armedNow" in code || "fun reset" in code)
        assertTrue(code, "fun swallowDecoderOutput(): Boolean = false" in code)
        assertTrue(code, "fun takeFocusCycle(): Boolean = false" in code)
        assertTrue(code, "fun decoderRestarted() = Unit" in code)
        assertFalse("the encoder mute went with its watch", "muteEncoderOutput" in code || "encoderVerdictGiven" in code)
    }

    @Test
    fun `the main source asks the faults and never arms them`() {
        val allowed = setOf("swallowDecoderOutput", "decoderRestarted", "takeFocusCycle")
        val used = mainSources().flatMap { f ->
            Regex("""FaultInjection\.(\w+)\(""").findAll(f.readText()).map { it.groupValues[1] to f.name }.toList()
        }.filterNot { (member, _) -> member == "Fault" && false }
        val notAllowed = used.filter { (member, _) -> member !in allowed }
        assertEquals("main arms or lists a fault: $notAllowed", emptyList<Pair<String, String>>(), notAllowed)
        assertEquals("the three places that ask (VideoDecoder 2, AapTransport 1)", 3, used.size)
    }

    @Test
    fun `the manifest of a release holds nothing of the debug source set`() {
        // The test activities are in src/debug/AndroidManifest.xml, merged into the debug build only; the main manifest names none of the debug package.
        assertFalse(text("main/AndroidManifest.xml").contains(".debug."))
    }
}
