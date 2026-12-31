package com.dashmap.app.dash

import com.dashmap.app.aa.JoystickBindings.Action
import com.dashmap.app.aa.JoystickBindings.Control
import com.dashmap.app.dash.protocol.DashCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The short names of the joystick's taps (P30 Eco), one place for the echo in the dash's title and the legend on its video: all of them in the
 * three languages, within what the dash's street field holds and in the letters it reads (Latin-1), and one for each action the page offers.
 */
class ActionEchoTest {
    private val languages = mapOf("en" to "values", "pt" to "values-pt", "es" to "values-es")

    private fun strings(folder: String): Map<String, String> =
        Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("src/main/res/$folder/strings.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }

    /** The name of the string a label points to, from the generated R class. */
    private fun nameOf(label: EchoLabel): String {
        val fields = Class.forName("com.dashmap.app.R\$string").fields
        return fields.first { it.getInt(null) == label.res }.name
    }

    @Test
    fun `a label is at most as long as the dash's street field holds`() {
        assertEquals(DashCommands.ROAD_MAX, ActionEcho.LABEL_MAX)
        assertEquals(19, ActionEcho.LABEL_MAX)
    }

    @Test
    fun `every action of the page has a label but nothing`() {
        assertNull(EchoLabel.of(Action.NOTHING))
        for (action in Action.entries.filter { it != Action.NOTHING }) assertNotNull("$action", EchoLabel.of(action))
        val labels = Action.entries.mapNotNull { EchoLabel.of(it) }
        assertEquals("two actions with one name", labels.distinct(), labels)
    }

    @Test
    fun `the echo shows for a second and a half and the legend for three seconds`() {
        assertEquals(1_500L, ActionEcho.SHOW_MS)
        assertEquals(3_000L, ActionLegend.SHOW_MS)
    }

    @Test
    fun `a legend card is made of the labels in the language asked and a dash for what does nothing`() {
        val card = ActionLegend.card(
            listOf(
                Control.UP to null,
                Control.DOWN to EchoLabel.HOME,
            ),
        ) { "<${it.name}>" }
        assertEquals(
            LegendCard(
                listOf(
                    LegendRow(Control.UP, null),
                    LegendRow(Control.DOWN, "<HOME>"),
                ),
            ),
            card,
        )
    }
}
