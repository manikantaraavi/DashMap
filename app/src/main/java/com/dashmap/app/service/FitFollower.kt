package com.dashmap.app.service

import com.dashmap.app.aa.AaScreen
import com.dashmap.app.settings.DashMapSettings
import com.dashmap.app.video.FrameFit

/**
 * The navigation apps (Waze, Google Maps) can have a crop of their own, and everything else, the app menu too, shares the apps' ([DashMapSettings.mappingFor]): the projection follows the screen Android Auto
 * shows (com.dashmap.app.aa.AaScreens, from the picture) with the fit made for it
 * ([DashMapSettings.mappingFor]); each switch goes to the ride log. No settings (a test's sides), nothing.
 */
class FitFollower(
    private val settings: () -> DashMapSettings?,
    private val remap: (FrameFit.Mapping) -> Unit,
    private val say: (String) -> Unit,
) {
    fun on(screen: AaScreen) {
        val s = settings() ?: return
        val mapping = s.mappingFor(screen)
        say("the fit for ${name(screen)}: $mapping")
        remap(mapping)
    }

    private fun name(screen: AaScreen) = when (screen) {
        AaScreen.NAV -> "navigation (Waze, Google Maps)"
        AaScreen.MENU -> "the apps (the app menu)"
        else -> "the apps"
    }
}
