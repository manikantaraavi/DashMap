package com.dashmap.app.aa

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import kotlinx.coroutines.delay

/**
 * Android Auto starts the last music by itself a few seconds after it connects ("Start music automatically", on by default). Nobody asked for it, so what
 * starts right after a session opens is paused, once. Music that was already playing is left alone, also over a short drop of the session. It never presses play.
 */
internal class QuietMusic(private val clock: () -> Long) {
    private var playedAt: Long? = null

    /** The session ended, with or without music. */
    @Synchronized
    fun ended(playing: Boolean) {
        playedAt = if (playing) clock() else null
    }

    /** A session opened: whether music that starts now is Android Auto's doing and not the rider's. */
    @Synchronized
    fun watch(playing: Boolean): Boolean {
        val before = playedAt
        return !playing && (before == null || clock() - before > SAME_RIDE_MS)
    }

    companion object {
        const val SAME_RIDE_MS = 120_000L
        private const val WATCH_MS = 12_000L
        private const val LOOK_MS = 150L

        fun playing(context: Context): Boolean = audio(context).isMusicActive

        /** Waits for music to start by itself and pauses it; true when it did. */
        suspend fun pauseWhatStarts(context: Context): Boolean {
            val audio = audio(context)
            repeat((WATCH_MS / LOOK_MS).toInt()) {
                if (audio.isMusicActive) {
                    for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) audio.dispatchMediaKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PAUSE))
                    return true
                }
                delay(LOOK_MS)
            }
            return false
        }

        private fun audio(context: Context) = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
}
