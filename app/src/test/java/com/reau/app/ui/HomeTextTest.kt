package com.reau.app.ui

import com.reau.app.aa.AaLinkState
import com.reau.app.service.DashLink
import com.reau.app.service.Headline
import com.reau.app.service.Phase
import com.reau.app.service.Projection
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTextTest {
    @Test
    fun `the map counts as on only when it streams`() {
        val good = Headline.entries.filter { HomeText.of(it).tone == HomeText.Tone.GOOD }
        assertEquals(listOf(Headline.STREAMING, Headline.CARD).toSet(), good.toSet())
    }

    @Test
    fun `what the rider has to fix leads to the place where it is fixed`() {
        assertEquals(HomeText.Fix.ANDROID_AUTO, HomeText.of(Headline.ANDROID_AUTO_SERVER_OFF).fix)
        assertEquals(HomeText.Fix.WIFI, HomeText.of(Headline.WIFI_OFF).fix)
        assertEquals(HomeText.Fix.SETUP, HomeText.of(Headline.DASH_NAME_NEEDED).fix)
    }

    @Test
    fun `a dash on its analog screen is never called map on`() {
        val p = Projection(phase = Phase.RUNNING, androidAuto = AaLinkState.ACTIVE, dash = DashLink.READY)
        val analog = com.reau.app.service.ProjectionMachine.step(p, com.reau.app.service.ProjectionEvent.DashAnalog(true)).state
        assertEquals(Headline.DASH_ANALOG, analog.headline)
        assertEquals(HomeText.Side.NEEDS_YOU, HomeText.dash(analog))
        val digital = com.reau.app.service.ProjectionMachine.step(analog, com.reau.app.service.ProjectionEvent.DashAnalog(false)).state
        assertEquals(Headline.STREAMING, digital.headline)
        assertEquals("Android Auto's own trouble is told first", Headline.ANDROID_AUTO_SERVER_OFF, analog.copy(androidAuto = AaLinkState.SERVER_OFF).headline)
    }

    @Test
    fun `each side says connected on its own`() {
        val p = Projection(phase = Phase.RUNNING, androidAuto = AaLinkState.ACTIVE, dash = DashLink.DROPPED)
        assertEquals(HomeText.Side.ON, HomeText.androidAuto(p))
        assertEquals(HomeText.Side.BUSY, HomeText.dash(p))
        assertEquals(HomeText.Side.OFF, HomeText.dash(p.copy(phase = Phase.STOPPED)))
    }
}
