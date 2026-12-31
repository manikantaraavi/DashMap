package com.dashmap.app.garage

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GarageTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val chain = GarageDefaults.PARTS.first { it.id == "chain" }
    private val oil = GarageDefaults.PARTS.first { it.id == "oil" }
    private val valves = GarageDefaults.PARTS.first { it.id == "valves" }

    private fun service(km: Int, day: LocalDate, vararg parts: String) = Service("s$km", "Service", km, day, parts = parts.toSet())

    private fun fill(km: Int, litres: Int, full: Boolean = true) = Fill("f$km", km, today, litres * 1000, 100, full)

    @Test
    fun `a chain done at 3,000 km is late by 233 at 3,733`() {
        val g = Garage(odometer = 3_733).with(service(3_000, today, "chain"))
        val due = g.due(chain, today)!!
        assertEquals(-233L, due.left)
        assertTrue(due.inKm && due.late)
        assertEquals(chain, g.urgent(today)!!.first)
        assertTrue(g.needsYou(today))
    }

    @Test
    fun `time counts when it runs out before the distance`() {
        val g = Garage(odometer = 3_100).with(service(3_000, today.minusMonths(6), "oil"))
        val due = g.due(oil, today)!!
        assertFalse(due.inKm)
        assertEquals(today.minusMonths(6).plusMonths(12).toEpochDay() - today.toEpochDay(), due.left)
    }

    @Test
    fun `what was never logged is not called late`() {
        assertNull("no odometer yet", Garage().due(chain, today))
        assertNull("gone by, but maybe done", Garage(odometer = 3_733).due(chain, today))
        assertEquals("the first valve check comes at 10,000", 6_267L, Garage(odometer = 3_733).due(valves, today)!!.left)
        assertFalse(Garage(odometer = 90_000).needsYou(today))
    }

    @Test
    fun `after the first time the usual interval counts`() {
        val g = Garage(odometer = 10_000).with(service(10_000, today, "valves"))
        assertEquals(0f, g.due(valves, today)!!.used, 0f)
        assertEquals("not the first 10,000 again", 15_000L, g.copy(odometer = 15_000).due(valves, today)!!.left)
    }

    @Test
    fun `each free service comes with the manual's list for its distance`() {
        val g = Garage()
        fun ids(km: Int) = g.askedAt(km).map { it.id }.toSet()
        assertTrue("500: the first oil change and the pads", ids(500).containsAll(setOf("oil", "brake_pads", "bolts", "brake_hoses")))
        assertFalse("500: no air filter yet", "air_filter" in ids(500))
        assertFalse("5,000: the oil is only looked at", "oil" in ids(5_000))
        assertTrue("10,000", ids(10_000).containsAll(setOf("oil", "air_filter", "valves", "brake_pads")))
        assertFalse("30,000: no valves in the table", "valves" in ids(30_000))
        assertTrue("30,000", ids(30_000).containsAll(setOf("coolant", "pump_strainer")))
        assertTrue("40,000", ids(40_000).containsAll(setOf("valves", "spark_plug_new", "throttle", "cush_rubbers")))
    }

    @Test
    fun `every part has its own id and can be logged by itself`() {
        assertEquals(GarageDefaults.PARTS.size, GarageDefaults.PARTS.map { it.id }.toSet().size)
        for (part in GarageDefaults.PARTS) {
            val g = Garage(odometer = 12_000).with(service(12_000, today, part.id))
            assertEquals(part.name, listOf(part), g.parts.filter { g.lastDone(it) != null })
            assertEquals(part.name, 0f, g.due(part, today)!!.used, 0f)
        }
    }

    @Test
    fun `a paper about to run out shows the dot`() {
        assertFalse(Garage().with(Paper("p", "Insurance", today.plusDays(30))).needsYou(today))
        assertTrue(Garage().with(Paper("p", "Insurance", today.plusDays(5))).needsYou(today))
    }

    @Test
    fun `economy goes from full tank to full tank and counts what was added between`() {
        val g = Garage(fills = listOf(fill(1_600, 10), fill(1_000, 12), fill(1_300, 5, full = false)))
        val economy = g.economy()
        assertEquals(mapOf("f1600" to 40f), economy.of)
        assertEquals(40f, economy.average!!, 0.001f)
        assertNull(Garage(fills = listOf(fill(1_000, 12))).economy().average)
    }

    @Test
    fun `an older record never turns the odometer back`() {
        assertEquals(3_733, Garage(odometer = 3_733).with(service(498, today)).odometer)
        assertEquals(3_800, Garage(odometer = 3_733).with(fill(3_800, 9)).odometer)
    }

    @Test
    fun `saving a record again changes it and deleting takes only that one`() {
        val g = Garage().with(service(500, today)).with(service(900, today)).with(service(500, today).copy(cost = 7))
        assertEquals(listOf(7, null), g.services.map { it.cost })
        assertEquals(listOf("s900"), g.without("s500").services.map { it.id })
    }

    private val everything = Garage(odometer = 3_733, bike = Bike("V\tIN", "E\\1", "R", today, "Kaza\nBrown"))
        .with(Service("a", "3rd \"service\"", 3_000, today, 2_345, false, setOf("oil", "chain"), "free_3", "line one\nline\ttwo \\n", "file-1.pdf"))
        .with(service(10, today))
        .with(fill(1_000, 12, full = false).copy(cost = null))
        .with(Paper("p", "PUC", today, "file-2.jpg"))
        .with(Paper("q", "RC"))
        .without("free_1").without("coolant")

    @Test
    fun `what is written is read back the same`() {
        val read = GarageText.read(GarageText.write(everything))
        assertTrue(read.clean)
        assertEquals(everything, read.garage)
        assertEquals(Garage(), GarageText.read(GarageText.write(Garage())).garage)
    }

    @Test
    fun `one damaged line does not take the others with it`() {
        val read = GarageText.read(GarageText.write(everything).replace("fill\tf1000\t1000", "fill\tf1000\tx"))
        assertFalse(read.clean)
        assertEquals(everything.copy(fills = emptyList()), read.garage)
        assertFalse(GarageText.read("something else").clean)
    }

    @Test
    fun `the records survive on the disk and damaged ones are kept aside`() {
        val folder = Files.createTempDirectory("garage").toFile()
        try {
            assertEquals(Garage(), GarageStore(folder).read())
            GarageStore(folder).write(everything)
            assertEquals(everything, GarageStore(folder).read())
            assertNull(folder.list()!!.firstOrNull { it.startsWith("garage-damaged") })
            File(folder, "garage.txt").appendText("fill\tbroken\n")
            assertEquals(everything, GarageStore(folder).read())
            assertNotNull(folder.list()!!.firstOrNull { it.startsWith("garage-damaged") })
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun `only old files that no record names are swept away`() {
        val folder = Files.createTempDirectory("garage").toFile()
        try {
            val store = GarageStore(folder)
            store.write(everything)
            val old = listOf("file-1.pdf", "file-9.jpg").map { File(folder, it).apply { writeText("x") } }
            old.forEach { it.setLastModified(System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000) }
            val fresh = File(folder, "file-10.jpg").apply { writeText("x") }
            store.read()
            assertEquals(listOf(true, false, true), listOf(old[0], old[1], fresh).map { it.exists() })
        } finally {
            folder.deleteRecursively()
        }
    }

    private fun inTwoFolders(check: (File, File) -> Unit) {
        val folders = List(2) { Files.createTempDirectory("garage").toFile() }
        try {
            check(folders[0], folders[1])
        } finally {
            folders.forEach { it.deleteRecursively() }
        }
    }

    @Test
    fun `a backup brings the records and the invoices to another phone`() = inTwoFolders { one, two ->
        GarageStore(one).write(everything)
        File(one, "file-1.pdf").writeText("invoice")
        val zip = ByteArrayOutputStream().also { GarageStore(one).pack(it) }.toByteArray()
        GarageStore(two).write(Garage(odometer = 1))
        assertEquals(everything, GarageStore(two).unpack(zip.inputStream()))
        assertEquals(everything, GarageStore(two).read())
        assertEquals("invoice", File(two, "file-1.pdf").readText())
        assertFalse(File(two, "restoring").exists())
    }

    @Test
    fun `a file that is not a backup changes nothing and writes nothing outside`() = inTwoFolders { one, two ->
        fun zip(vararg entries: Pair<String, String>) = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { z -> entries.forEach { (name, text) -> z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()) } }
        }.toByteArray()
        val good = GarageText.write(everything)
        GarageStore(one).write(Garage(odometer = 7))
        val bad = listOf(
            "not a zip".toByteArray(), zip("other.txt" to "x"), zip("garage.txt" to good, "../${two.name}/file-1.pdf" to "x"),
            zip("garage.txt" to good + "fill\tbroken\n"), zip("file-1.pdf" to "x"),
        )
        for (bytes in bad) {
            assertTrue(runCatching { GarageStore(one).unpack(bytes.inputStream()) }.isFailure)
            assertEquals(7, GarageStore(one).read().odometer)
        }
        assertEquals(0, two.list()!!.size)
    }
}
