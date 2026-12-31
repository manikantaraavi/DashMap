package com.dashmap.app.service

import com.dashmap.app.R
import com.dashmap.app.aa.AaLinkState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The guided repair of Android Auto (0.4.1), as the rider meets it: after a change of the USB left its server mute for two negotiations, the notification, the
 * main screen, the lock screen and the pocket's black screen say the steps (stop and start its head unit server, in its own menu) and the tap opens its settings.
 * Android Auto's settings opened by DashMap alone cured none of two mutes on 28/11/2026; the rider's stop and start cured four of four.
 */
class AaRepairNoticeTest {
    private val main = "src/main/java/com/dashmap/app/"
    private fun source(path: String) = File(main + path).readText()

    private fun running(aa: AaLinkState = AaLinkState.CONNECTING, repair: Boolean = true) =
        Projection(phase = Phase.RUNNING, androidAuto = aa, dash = DashLink.READY, aaRepair = repair)

    // -- the state ---------------------------------------------------------------------------------------------------------------

    @Test
    fun `the alarm is up while the request stands and Android Auto has no session, never for a card or a stopped projection`() {
        assertTrue(running(AaLinkState.CONNECTING).repairAlarm)
        assertTrue(running(AaLinkState.UNRESPONSIVE).repairAlarm)
        assertFalse("a session is there", running(AaLinkState.ACTIVE).repairAlarm)
        assertFalse(running(repair = false).repairAlarm)
        assertFalse(running().copy(card = true).repairAlarm)
        assertFalse(Projection(aaRepair = true).repairAlarm)
    }

    @Test
    fun `the headline is the repair, before the not-responding and the server-off ones`() {
        assertEquals(Headline.ANDROID_AUTO_REPAIR, running(AaLinkState.UNRESPONSIVE).headline)
        assertEquals(Headline.ANDROID_AUTO_REPAIR, running(AaLinkState.SERVER_OFF).headline)
        assertEquals(Headline.ANDROID_AUTO_UNRESPONSIVE, running(AaLinkState.UNRESPONSIVE, repair = false).headline)
    }

    // -- the alert ---------------------------------------------------------------------------------------------------------------

    @Test
    fun `the alert comes once with the state that raises the alarm and goes with the one that ends it`() {
        val before = running(repair = false)
        val raised = running(repair = true)
        assertEquals(listOf(StateAlerts.Alert.AA_REPAIR_SHOW), StateAlerts.between(before, raised))
        assertTrue("said once", StateAlerts.between(raised, raised.copy(androidAuto = AaLinkState.UNRESPONSIVE)).isEmpty())
        assertEquals(listOf(StateAlerts.Alert.AA_REPAIR_CLEAR), StateAlerts.between(raised, raised.copy(androidAuto = AaLinkState.ACTIVE)))
        assertEquals(listOf(StateAlerts.Alert.AA_REPAIR_CLEAR), StateAlerts.between(raised, raised.copy(aaRepair = false)))
        assertEquals("a stop takes it away", listOf(StateAlerts.Alert.AA_REPAIR_CLEAR), StateAlerts.between(raised, Projection(stopping = true)))
    }

    @Test
    fun `the receiver's request reaches the machine`() {
        val sides = source("service/LiveSides.kt")
        assertTrue(sides, "options.copy(onRepair = { needed -> report(ProjectionEvent.AndroidAutoRepair(needed)) })" in sides)
        assertNull(ProjectionMachine.step(running(repair = false), ProjectionEvent.AndroidAutoRepair(false)).effects.firstOrNull())
    }
}
