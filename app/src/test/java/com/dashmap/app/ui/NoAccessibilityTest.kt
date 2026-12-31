package com.dashmap.app.ui

import com.dashmap.app.R
import com.dashmap.app.aa.AaLinkState
import com.dashmap.app.service.DashLink
import com.dashmap.app.service.Headline
import com.dashmap.app.service.Phase
import com.dashmap.app.service.Projection
import com.dashmap.app.service.ProjectionNotification
import java.io.File
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DashMap has no accessibility service, and no screen, text, permission, manifest entry or line of code speaks of one (the service it had
 * until 0.3.0, and what lived only for it, are no longer in this repository, only in the git history up to the commit of 20/10/2026):
 * not in the server card, not in a dialog, not in the
 * permissions page, not in the settings, not in any text of the connection flow, not in the terms. Read from the files and the code, so
 * the unit test run proves it.
 *
 * Also no text, icon or name of the old "lite" edition is left in the app: there is one app, "DashMap".
 */
class NoAccessibilityTest {
    private val src = listOf(File("src"), File("app/src")).first { File(it, "main/res").isDirectory }

    /** Every `<string>` of a resource file, comments left out. */
    private fun read(file: File): Map<String, String> {
        if (!file.isFile) return emptyMap()
        val text = file.readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        val found = Regex("""<string\s+name="([^"]+)"[^>]*?(?:/>|>(.*?)</string>)""", RegexOption.DOT_MATCHES_ALL).findAll(text)
        return found.associate { it.groupValues[1] to it.groupValues[2].trim() }
    }

    /** Every text of [folder] ("values", "values-pt" or "values-es"), whatever the file of res/ it is in. */
    private fun strings(folder: String): Map<String, String> =
        File(src, "main/res/$folder").listFiles { f -> f.name.endsWith(".xml") }.orEmpty().sortedBy { it.name }.fold(emptyMap()) { all, f -> all + read(f) }

    /** What the phone shows in [folder]'s language: its texts over the default (English) ones. */
    private fun shownIn(folder: String): Map<String, String> = if (folder == "values") strings("values") else strings("values") + strings(folder)

    private val folders = listOf("values", "values-pt", "values-es")
    private val words = Regex("accessib|acessibil|accesibil|restricted setting|configura[çc][õo]es? restritas?|ajustes? restringidos?", RegexOption.IGNORE_CASE)

    /** The word lite alone ("satellite" and "satélite" are not it). */
    private val lite = Regex("(?<!\\p{L})lite(?!\\p{L})", RegexOption.IGNORE_CASE)

    private val names: Map<Int, String> = R.string::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == Int::class.javaPrimitiveType }
        .associate { it.getInt(null) to it.name }

    private fun name(id: Int) = names[id] ?: error("no string with the id $id")

    @Test
    fun `no text of the app mentions accessibility`() {
        for (folder in folders) {
            val offenders = strings(folder).filterValues { words.containsMatchIn(it) }.keys
            assertEquals("texts ($folder) that speak of accessibility", emptySet<String>(), offenders)
        }
    }

    @Test
    fun `the texts of the ask are gone from the resources`() {
        val gone = listOf(
            "aa_server_auto", "aa_server_accessibility_connected", "aa_server_accessibility_enabled", "aa_server_accessibility_off",
            "aa_server_service_off", "action_open_accessibility", "accessibility_ask_title", "accessibility_ask_text", "accessibility_ask_confirm",
            "perm_accessibility_title", "perm_accessibility_why", "permission_special_restricted", "action_allow_restricted",
            "permission_special_stuck", "permission_special_stuck_short", "server_title", "server_sub_on", "server_sub_off", "group_android_auto",
            "aa_server_accessibility_label", "aa_server_accessibility_description", "action_retry_aa_server", "aa_server_cover", "aa_server_cover_cancel",
            "aa_server_cover_stopping", "aa_server_cover_waiting", "aa_server_working", "aa_server_stopping", "aa_server_started", "aa_server_locked",
            "aa_server_left_on", "cover_step_open", "cover_step_menu", "cover_step_start", "cover_step_stop", "cover_hint",
            "aa_unresponsive_by_hand_warning", "sub_unresponsive_by_hand", "notif_text_unresponsive_by_hand",
        )
        for (folder in folders) assertEquals("$folder still has", emptyList<String>(), gone.filter { it in strings(folder) })
    }

    @Test
    fun `no code, resource or manifest entry of the app has anything of an accessibility service`() {
        val forbidden = listOf(
            "android.accessibilityservice", "android.view.accessibility", "AccessibilityService", "AccessibilityManager", "AccessibilityNodeInfo",
            "AccessibilityEvent", "AccessibilityWindowInfo", "ACTION_ACCESSIBILITY_SETTINGS", "ACCESSIBILITY_DETAILS_SETTINGS", "openAccessibilitySettings",
            "AaServerAccessibilityService", "aa_server_accessibility", "BIND_ACCESSIBILITY_SERVICE",
        )
        val files = File(src, "main").walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml", "md", "txt", "pro") }.toList()
        assertTrue("${files.size} files read", files.size > 100)
        val offenders = files.flatMap { f -> forbidden.filter { it in f.readText() }.map { "${f.name}: $it" } }
        assertEquals(emptyList<String>(), offenders)
        assertFalse("the dialog's file is gone", File(src, "main/java/com/dashmap/app/ui/AccessibilityAsk.kt").exists())
        assertFalse("the service's file is gone", File(src, "main/java/com/dashmap/app/service/AaServerAccessibilityService.kt").exists())
        assertFalse("the service's settings file is gone", File(src, "main/res/xml/aa_server_accessibility.xml").exists())
    }

    /** Every combination the projection can be in, so that every headline and line of the main screen is met. */
    private fun projections(): List<Projection> = buildList {
        add(Projection())
        add(Projection(problem = "x"))
        add(Projection(phase = Phase.PREPARING))
        for (aa in AaLinkState.entries) for (dash in DashLink.entries) for (card in listOf(false, true)) {
            for (network in listOf(false, true)) for (noVideo in listOf(false, true)) for (stale in listOf(false, true)) {
                for (firstJoin in listOf(false, true)) {
                    add(
                        Projection(
                            phase = Phase.RUNNING, androidAuto = aa, dash = dash, card = card, networkServer = network,
                            aaNoVideo = noVideo, aaImageStale = stale, dashFirstJoin = firstJoin,
                        ),
                    )
                }
            }
        }
    }
}
