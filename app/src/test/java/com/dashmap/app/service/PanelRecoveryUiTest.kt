package com.dashmap.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * "Recover the dash's picture" is a debug build's tool and a release has none of it: no button, no action in the notification, no question, no command taken by the
 * service, no tool built. The decisions are functions of the build, so these ask them as a release; and the places of the main source that reach the tool each have
 * their guard (read from the source, as the project's other "is wired" tests do).
 */
class PanelRecoveryUiTest {
    private val main = File("src/main/java/com/dashmap/app")
    private fun text(path: String) = File(main, path).readText()

    @Test
    fun `the button shows only in a debug build with the projection running and the dash ready`() {
        assertTrue(PanelRecoveryUi.buttonShown(Phase.RUNNING, DashLink.READY, debugBuild = true))
        for (phase in Phase.entries) for (dash in DashLink.entries) {
            assertFalse("a release shows no button ($phase, $dash)", PanelRecoveryUi.buttonShown(phase, dash, debugBuild = false))
            if (phase != Phase.RUNNING || dash != DashLink.READY) assertFalse("not with $phase and $dash", PanelRecoveryUi.buttonShown(phase, dash, debugBuild = true))
        }
    }

    @Test
    fun `the notification's action shows only in a debug build, while the picture is going to the dash, and not in the card mode`() {
        assertTrue(PanelRecoveryUi.actionShown(Headline.STREAMING, card = false, debugBuild = true))
        assertFalse(PanelRecoveryUi.actionShown(Headline.STREAMING, card = true, debugBuild = true))
        for (headline in Headline.entries) {
            for (card in listOf(false, true)) assertFalse("a release has no action ($headline, card $card)", PanelRecoveryUi.actionShown(headline, card, debugBuild = false))
            if (headline != Headline.STREAMING) assertFalse("no action with $headline", PanelRecoveryUi.actionShown(headline, card = false, debugBuild = true))
        }
    }

    @Test
    fun `a release has no tool at all and a debug build has it`() {
        assertFalse(PanelRecoveryUi.enabled(debugBuild = false))
        assertTrue(PanelRecoveryUi.enabled(debugBuild = true))
    }

    @Test
    fun `the service takes the commands only in a debug build with the projection running`() {
        assertTrue(PanelRecoveryUi.commandApplies(Phase.RUNNING, debugBuild = true))
        assertFalse(PanelRecoveryUi.commandApplies(Phase.PREPARING, debugBuild = true))
        assertFalse(PanelRecoveryUi.commandApplies(Phase.STOPPED, debugBuild = true))
        for (phase in Phase.entries) assertFalse(PanelRecoveryUi.commandApplies(phase, debugBuild = false))
    }

    @Test
    fun `the sides hand the tool's 06 05 AA to the session, not a stub`() {
        val sides = text("service/LiveSides.kt")
        assertTrue(sides.contains("override fun navigationOff() = session.recoveryNavigationOff()"))
        assertTrue(sides.contains("override fun projectionOff() = session.recoveryProjectionOff()"))
        assertTrue(sides.contains("override fun exitHolds() = session.recoveryExitHeld()"))
    }

    @Test
    fun `a command that arrives in a release is ignored with a line in the log`() {
        val command = text("service/ProjectionService.kt").substringAfter("private fun recoverCommand(").substringBefore("private fun markNote")
        assertTrue(command, command.substringBefore("action == ACTION_RECOVER ->").contains("log(\"recover: \$action ignored, this build has no such tool\")"))
    }

    @Test
    fun `the commands of the service are the three actions of the tool and no joystick key is bound to it`() {
        val service = text("service/ProjectionService.kt")
        for (a in listOf("ACTION_RECOVER ", "ACTION_RECOVER_YES", "ACTION_RECOVER_NO")) assertTrue(a, service.contains(a))
        for (f in listOf("aa/JoystickMap.kt", "aa/JoystickBindings.kt", "dash/RingByPress.kt")) {
            val file = File(main, f)
            if (file.exists()) assertFalse("$f has no shortcut to the recovery", file.readText().contains("recover", ignoreCase = true))
        }
    }
}
