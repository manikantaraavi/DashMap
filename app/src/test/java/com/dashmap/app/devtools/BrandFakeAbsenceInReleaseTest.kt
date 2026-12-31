package com.dashmap.app.devtools

import com.dashmap.app.ui.KeepAliveGuide
import com.dashmap.app.ui.KeepAliveGuide.Brand
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fake brand never exists in a release (26/11/2026, the owner's request): the release stub answers none and writes nothing, the main source only asks the one question and
 * writes the one line through it, nothing of the row, its tags, its texts or its log line is in the main source or in the release source set, and without a fake the guide reads
 * the phone's own maker, which is all a release has. The benchmark build uses the release code, so it is held by the same.
 */
class BrandFakeAbsenceInReleaseTest {
    private val root = File("src")
    private fun kotlin(dir: String): List<File> = File(root, dir).walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    private fun code(file: File) = file.readLines().filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("/*") || it.trimStart().startsWith("//") }.joinToString("\n")

    @Test
    fun `the release stub answers none, writes nothing and holds no state`() {
        val stub = code(File(root, "release/java/com/dashmap/app/devtools/BrandFake.kt"))
        assertTrue(stub, "fun maker(): String? = null" in stub && "fun logWhenActive() = Unit" in stub)
        assertEquals("only the two functions", 2, Regex("""\bfun\b""").findAll(stub).count())
        assertFalse(stub, "var " in stub || "val " in stub || "StateFlow" in stub || "RideDiagnostics" in stub || "xiaomi" in stub.lowercase() || "realme" in stub.lowercase())
    }

    @Test
    fun `the main source does not read the phone's maker anywhere else, so the one place of the fake is the only place`() {
        for (f in kotlin("main")) {
            val body = code(f)
            if (f.name != "KeepAliveGuide.kt") assertFalse("${f.name} reads the brand by itself", "brandOf(" in body || "brandFor(" in body)
        }
        val guide = code(File(root, "main/java/com/dashmap/app/ui/KeepAliveGuide.kt"))
        assertEquals("one place reads the phone's own maker", 1, Regex("""Build\.MANUFACTURER""").findAll(guide).count())
        assertTrue(guide, "brandFor(android.os.Build.MANUFACTURER, android.os.Build.BRAND, com.dashmap.app.devtools.BrandFake.maker())" in guide)
    }

    @Test
    fun `without a fake the guide reads the phone's own maker, which is all a release has`() {
        assertEquals(Brand.OTHER, KeepAliveGuide.brandFor("motorola", "motorola", null))
        assertEquals(Brand.XIAOMI, KeepAliveGuide.brandFor("Xiaomi", "Redmi", null))
        assertEquals(Brand.OPPO, KeepAliveGuide.brandFor("realme", "realme", null))
    }

    @Test
    fun `nothing of the fake's row, tags, choices or log line is in the main source or in the release source set`() {
        for (file in kotlin("main") + kotlin("release")) {
            val body = file.readText()
            assertFalse("${file.name} has the log line", "brand faked as" in body || "brand fake ended" in body)
            assertFalse("${file.name} has the row", "BrandFakeRows" in body || "debug_brand" in body)
            assertFalse("${file.name} picks a fake", "Choice.XIAOMI" in body || "Choice.REALME" in body || "BrandFake.choose" in body || "BrandFake.choice" in body)
        }
    }
}
