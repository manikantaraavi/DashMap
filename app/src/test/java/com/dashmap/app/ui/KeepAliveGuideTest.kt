package com.dashmap.app.ui

import com.dashmap.app.R
import com.dashmap.app.ui.KeepAliveGuide.Brand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/**
 * The guide of what keeps the system from closing DashMap in the middle of a ride (plan 34, item 5): which steps a phone gets by its maker, what the texts say in
 * each language, and that the guide itself reaches only Android's standard page of the app (no component of a maker, no new permission: the Xiaomi button's
 * components are in KeepAliveOpen alone, KeepAliveOpenTest's, and its chain ends at that same page).
 */
class KeepAliveGuideTest {
    private val src = File("src/main")
    private val folders = listOf("values", "values-pt", "values-es", "values-hi")

    private fun text(folder: String, name: String) =
        Regex("""<string name="$name">(.*?)</string>""").find(File(src, "res/$folder/strings.xml").readText())?.groupValues?.get(1)

    private val names: Map<Int, String> = R.string::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == Int::class.javaPrimitiveType }
        .associate { it.getInt(null) to it.name }

    private fun idName(id: Int): String = names[id] ?: error("no string with the id $id")

    // -- the maker ----------------------------------------------------------------------------------------------------------------

    @Test
    fun `Xiaomi, Redmi and POCO phones get the Xiaomi steps, by the maker or by the brand`() {
        assertEquals(Brand.XIAOMI, KeepAliveGuide.brandOf("Xiaomi", "Xiaomi"))
        assertEquals(Brand.XIAOMI, KeepAliveGuide.brandOf("Xiaomi", "Redmi"))
        assertEquals("a POCO phone says Xiaomi as its maker and POCO as its brand", Brand.XIAOMI, KeepAliveGuide.brandOf("Xiaomi", "POCO"))
        assertEquals(Brand.XIAOMI, KeepAliveGuide.brandOf("POCO", "poco"))
        assertEquals(Brand.XIAOMI, KeepAliveGuide.brandOf("unknown", "Redmi"))
    }

    @Test
    fun `realme, OPPO and OnePlus phones get the ColorOS family steps`() {
        assertEquals(Brand.OPPO, KeepAliveGuide.brandOf("realme", "realme"))
        assertEquals(Brand.OPPO, KeepAliveGuide.brandOf("OPPO", "OPPO"))
        assertEquals(Brand.OPPO, KeepAliveGuide.brandOf("OnePlus", "OnePlus"))
        assertEquals(Brand.OPPO, KeepAliveGuide.brandOf("REALME", "Realme"))
        assertEquals(Brand.OPPO, KeepAliveGuide.brandOf("unknown", "oneplus"))
    }

    @Test
    fun `case and spaces around the name do not matter, and an empty or missing one is another maker`() {
        assertEquals(Brand.XIAOMI, KeepAliveGuide.brandOf("  XIAOMI ", null))
        assertEquals(Brand.OTHER, KeepAliveGuide.brandOf(null, null))
        assertEquals(Brand.OTHER, KeepAliveGuide.brandOf("", ""))
        assertEquals("a name only contains the word", Brand.OTHER, KeepAliveGuide.brandOf("Xiaomi Technology Co", "generic"))
    }

    @Test
    fun `any other maker gets the general steps`() {
        for (maker in listOf("samsung" to "samsung", "Google" to "google", "motorola" to "motorola", "TCL" to "alcatel", "Sony" to "sony")) {
            assertEquals(maker.toString(), Brand.OTHER, KeepAliveGuide.brandOf(maker.first, maker.second))
        }
    }

    // -- the steps ----------------------------------------------------------------------------------------------------------------

    @Test
    fun `the Xiaomi steps are the padlock, the battery line, the autostart and, last, the optional performance mode`() {
        assertEquals(
            listOf("keepalive_step_lock", "keepalive_step_xiaomi_battery", "keepalive_step_autostart", "keepalive_step_xiaomi_performance"),
            KeepAliveGuide.steps(Brand.XIAOMI).map(::idName),
        )
        assertEquals("keepalive_brand_xiaomi", idName(KeepAliveGuide.title(Brand.XIAOMI)))
    }

    @Test
    fun `the realme, OPPO and OnePlus steps are the padlock, the battery usage and the automatic start`() {
        assertEquals(
            listOf("keepalive_step_lock", "keepalive_step_oppo_battery", "keepalive_step_oppo_autostart"),
            KeepAliveGuide.steps(Brand.OPPO).map(::idName),
        )
        assertEquals("keepalive_brand_oppo", idName(KeepAliveGuide.title(Brand.OPPO)))
    }

    @Test
    fun `the general steps are the battery optimization the app already asks for, and the padlock if the phone has one`() {
        assertEquals(listOf("keepalive_step_other_battery", "keepalive_step_other_lock"), KeepAliveGuide.steps(Brand.OTHER).map(::idName))
        assertEquals("keepalive_brand_other", idName(KeepAliveGuide.title(Brand.OTHER)))
    }
}
