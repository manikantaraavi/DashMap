package com.dashmap.app.service

import com.dashmap.app.dash.DashState
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashAwayTest {
    private val scope = CoroutineScope(Dispatchers.Default)
    private val told = CopyOnWriteArrayList<Boolean>()

    @After fun end() = scope.cancel()

    private fun follow(state: MutableStateFlow<DashState>, awayMs: Long) = scope.launch { DashAway.follow(state, awayMs) { told += it } }

    private fun await(what: String, until: () -> Boolean) {
        val end = System.nanoTime() + 8_000_000_000L
        while (!until()) {
            assertTrue("timed out waiting for $what: $told", System.nanoTime() < end)
            Thread.sleep(5)
        }
    }

    @Test
    fun `the map rests once there has been no dash for a while, and is back as soon as one answers`() {
        val state = MutableStateFlow(DashState.STREAMING)
        follow(state, awayMs = 100)
        await("the dash") { told.toList() == listOf(false) }
        state.value = DashState.ERROR
        await("the rest") { told.toList() == listOf(false, true) }
        state.value = DashState.AUTHENTICATING
        await("the map back") { told.toList() == listOf(false, true, false) }
    }

    @Test
    fun `before the first dash has answered the map never rests, however long the Wi-Fi takes`() {
        val state = MutableStateFlow(DashState.IDLE)
        follow(state, awayMs = 20)
        await("the start") { told.isNotEmpty() }
        state.value = DashState.CONNECTING
        Thread.sleep(200)
        state.value = DashState.ERROR
        Thread.sleep(200)
        assertFalse("$told", true in told)
    }

    @Test
    fun `a short drop does not stop the map`() {
        val state = MutableStateFlow(DashState.STREAMING)
        follow(state, awayMs = 60_000)
        await("the dash") { told.isNotEmpty() }
        state.value = DashState.ERROR
        Thread.sleep(50)
        state.value = DashState.READY
        Thread.sleep(50)
        assertFalse("$told", true in told)
    }

    @Test
    fun `only a dash that answers counts as one`() {
        assertEquals(listOf(DashState.AUTHENTICATING, DashState.READY, DashState.STREAMING), DashState.entries.filter(DashAway::answers))
    }
}
