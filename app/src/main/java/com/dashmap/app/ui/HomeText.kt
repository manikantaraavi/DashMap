package com.dashmap.app.ui

import androidx.annotation.StringRes
import com.dashmap.app.R
import com.dashmap.app.aa.AaLinkState
import com.dashmap.app.service.DashLink
import com.dashmap.app.service.Headline
import com.dashmap.app.service.Phase
import com.dashmap.app.service.Projection

/** What the home screen says for each state of the projection. No Android in it, so the unit tests see every state. */
object HomeText {
    /** The one button a state may offer besides start and stop. */
    enum class Fix { NONE, ANDROID_AUTO, WIFI, SETUP }

    enum class Tone { OFF, BUSY, GOOD, BAD }

    class Said(@param:StringRes val title: Int, @param:StringRes val help: Int, val tone: Tone, val fix: Fix = Fix.NONE)

    @Suppress("CyclomaticComplexMethod") // one line per state
    fun of(headline: Headline): Said = when (headline) {
        Headline.STOPPED -> Said(R.string.home_off, R.string.home_off_help, Tone.OFF)
        Headline.STOPPING -> Said(R.string.home_stopping, R.string.home_wait_help, Tone.BUSY)
        Headline.PROBLEM -> Said(R.string.home_problem, R.string.home_problem_help, Tone.BAD)
        Headline.PREPARING, Headline.CONNECTING, Headline.NETWORK_SERVER -> Said(R.string.home_connecting, R.string.home_connecting_help, Tone.BUSY)
        Headline.STREAMING, Headline.CARD -> Said(R.string.home_on, R.string.home_on_help, Tone.GOOD)
        Headline.DASH_ANALOG -> Said(R.string.home_analog, R.string.home_analog_help, Tone.BAD)
        Headline.ANDROID_AUTO_SERVER_OFF -> Said(R.string.home_server_off, R.string.setup_aa_help, Tone.BAD, Fix.ANDROID_AUTO)
        Headline.ANDROID_AUTO_UNRESPONSIVE, Headline.ANDROID_AUTO_REPAIR, Headline.ANDROID_AUTO_NOT_CALLING ->
            Said(R.string.home_aa_stuck, R.string.home_aa_stuck_help, Tone.BAD, Fix.ANDROID_AUTO)
        Headline.ANDROID_AUTO_CLOSING_PREVIOUS -> Said(R.string.home_aa_closing, R.string.home_aa_closing_help, Tone.BUSY)
        Headline.ANDROID_AUTO_NO_VIDEO, Headline.ANDROID_AUTO_IMAGE_STALE -> Said(R.string.home_no_picture, R.string.home_no_picture_help, Tone.BAD, Fix.ANDROID_AUTO)
        Headline.DASH_LOST -> Said(R.string.home_dash_lost, R.string.home_dash_lost_help, Tone.BUSY)
        Headline.DASH_SEARCHING -> Said(R.string.home_searching, R.string.home_searching_help, Tone.BUSY)
        Headline.DASH_JOIN_ASK -> Said(R.string.home_join, R.string.home_join_help, Tone.BUSY)
        Headline.DASH_TAKEN -> Said(R.string.home_taken, R.string.home_taken_help, Tone.BAD)
        Headline.DASH_NAME_NEEDED -> Said(R.string.home_name, R.string.home_name_help, Tone.BAD, Fix.SETUP)
        Headline.WIFI_OFF -> Said(R.string.home_wifi_off, R.string.home_wifi_off_help, Tone.BAD, Fix.WIFI)
    }

    /** One of the two sides, Android Auto or the dash: a word and the colour of its light. */
    enum class Side(@param:StringRes val text: Int, val tone: Tone) {
        OFF(R.string.side_off, Tone.OFF),
        BUSY(R.string.side_connecting, Tone.BUSY),
        ON(R.string.side_connected, Tone.GOOD),
        NEEDS_YOU(R.string.side_needs_you, Tone.BAD),
    }

    fun androidAuto(p: Projection): Side = when {
        p.phase == Phase.STOPPED -> Side.OFF
        p.androidAuto == AaLinkState.ACTIVE -> Side.ON
        p.androidAuto == AaLinkState.SERVER_OFF -> Side.NEEDS_YOU
        else -> Side.BUSY
    }

    fun dash(p: Projection): Side = when {
        p.phase == Phase.STOPPED -> Side.OFF
        p.dash == DashLink.READY -> if (p.dashAnalog && !p.card) Side.NEEDS_YOU else Side.ON
        p.dash == DashLink.TAKEN || p.dash == DashLink.NAME_NEEDED -> Side.NEEDS_YOU
        else -> Side.BUSY
    }
}
