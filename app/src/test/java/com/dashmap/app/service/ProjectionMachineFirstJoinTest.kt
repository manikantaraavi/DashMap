package com.dashmap.app.service

import com.dashmap.app.R
import com.dashmap.app.aa.AaLinkState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dash's Wi-Fi never approved by the rider: while Android's dialog is expected, the headline says so. */
class ProjectionMachineFirstJoinTest {
    private fun running(dash: DashLink, firstJoin: Boolean, wasReady: Boolean = false) = Projection(
        phase = Phase.RUNNING, androidAuto = AaLinkState.ACTIVE, dash = dash, dashFirstJoin = firstJoin, dashWasReady = wasReady,
    )

    @Test
    fun `asking for a network never approved says that Android may ask the rider`() {
        assertEquals(Headline.DASH_JOIN_ASK, running(DashLink.CONNECTING, firstJoin = true).headline)
    }

    @Test
    fun `between two tries of a network never approved the hint stays, with no flicker to looking`() {
        assertEquals(Headline.DASH_JOIN_ASK, running(DashLink.DROPPED, firstJoin = true).headline)
    }

    @Test
    fun `a network already approved keeps the old headlines`() {
        assertEquals(Headline.CONNECTING, running(DashLink.CONNECTING, firstJoin = false).headline)
        assertEquals(Headline.DASH_SEARCHING, running(DashLink.DROPPED, firstJoin = false).headline)
    }

    @Test
    fun `a dash lost after it was ready is lost, never a first approval`() {
        assertEquals(Headline.DASH_LOST, running(DashLink.DROPPED, firstJoin = true, wasReady = true).headline)
    }

    @Test
    fun `what the rider must act on comes before the hint`() {
        assertEquals(Headline.DASH_TAKEN, running(DashLink.TAKEN, firstJoin = true).headline)
        assertEquals(Headline.DASH_NAME_NEEDED, running(DashLink.NAME_NEEDED, firstJoin = true).headline)
        assertEquals(Headline.ANDROID_AUTO_SERVER_OFF, running(DashLink.CONNECTING, true).copy(androidAuto = AaLinkState.SERVER_OFF).headline)
        assertEquals(Headline.NETWORK_SERVER, running(DashLink.CONNECTING, true).copy(networkServer = true).headline)
    }

    @Test
    fun `the event sets and clears the flag of a running projection`() {
        val on = ProjectionMachine.step(running(DashLink.CONNECTING, false), ProjectionEvent.DashFirstJoin(true))
        assertTrue(on.state.dashFirstJoin)
        assertTrue("it only changes the state", on.effects.isEmpty())

        val off = ProjectionMachine.step(on.state, ProjectionEvent.DashFirstJoin(false))
        assertFalse(off.state.dashFirstJoin)
    }

    @Test
    fun `a stopped projection takes no first approval`() {
        val step = ProjectionMachine.step(Projection(), ProjectionEvent.DashFirstJoin(true))

        assertEquals(Projection(), step.state)
    }

    @Test
    fun `the dash being ready ends the first approval`() {
        val step = ProjectionMachine.step(running(DashLink.CONNECTING, true), ProjectionEvent.DashChanged(DashLink.READY))

        assertFalse(step.state.dashFirstJoin)
        assertEquals(Headline.STREAMING, step.state.headline)
    }

    @Test
    fun `switching off clears it with the rest`() {
        val step = ProjectionMachine.step(running(DashLink.CONNECTING, true), ProjectionEvent.Stop)

        assertFalse(step.state.dashFirstJoin)
    }

}
