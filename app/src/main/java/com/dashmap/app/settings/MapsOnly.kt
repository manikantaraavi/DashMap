package com.dashmap.app.settings

import android.content.Context
import androidx.core.content.edit
import com.dashmap.app.dash.BitrateMode

/**
 * This build's own setup: the map on the dash, the lightest video and nothing else. Everything that draws over the map, goes to the internet or
 * keeps the processor busy is off. Written once, at the first opening; what is changed in the settings after that is kept.
 */
object MapsOnly {
    private const val FILE = "maps_only"
    private const val KEY_DONE = "done"
    /** The name is from a test build and stays: a new one would write these settings again over what the rider chose. */
    private const val KEY_QUIET = "quiet_1_1_2"
    private const val NO_DASH_MINUTES = 5

    /** No voice from the map, and the bike's Wi-Fi only while the map is on (it is let go 5 minutes after the bike is switched off). */
    fun quiet(s: DashMapSettings): DashMapSettings = s.copy(mapVoice = false, autoJoinWifi = false, noDashStopMinutes = NO_DASH_MINUTES)

    fun of(s: DashMapSettings): DashMapSettings = quiet(s).copy(
        // Battery: the lighter pace (4 frames a second, 2 far from a turn), no recordings and no detailed log.
        videoPace = VideoPace.ORIGINAL,
        bitrateMode = BitrateMode.CBR,
        recordVideo = false,
        recordSessions = false,
        detailedLog = false,
        // The internet and the GPS: the weather, the info ring and the daily check for a newer version.
        dashWeather = false,
        infoRing = false,
        infoTitle = false,
        updateNotice = false,
        webView = false,
        // Only the map: no music, no calls (a call shows as its app's name, like any notification), no assistant, no other notices.
        dashMusic = false,
        dashAlbumArt = false,
        dashCaller = false,
        answerCalls = false,
        callCard = false,
        gemini = false,
        volumeCard = false,
        actionEcho = false,
        joystickLegend = false,
        spokenAlerts = false,
        // DashMap's dark lock screen keeps the display lit: here the phone's own screen simply goes off.
        lockMode = false,
    )

    fun applyOnce(context: Context) {
        val mark = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val done = mark.getBoolean(KEY_DONE, false)
        if (done && mark.getBoolean(KEY_QUIET, false)) return
        val store = SettingsStore.open(context)
        store.save(if (done) quiet(store.load()) else of(store.load()))
        mark.edit {
            putBoolean(KEY_DONE, true)
            putBoolean(KEY_QUIET, true)
        }
    }
}
