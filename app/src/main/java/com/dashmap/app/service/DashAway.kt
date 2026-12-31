package com.dashmap.app.service

import com.dashmap.app.dash.DashState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Whether the dash has gone. Away only after [AWAY_MS], so a short drop does not stop the map; back at once, as soon as a dash answers, so Android
 * Auto has its picture ready when the dash wants it. Never before a first answer: the first Wi-Fi join takes longer than that, and Android Auto, coming up
 * meanwhile, was refused its screen (a test build, 24/12/2026: the first Start brought no map).
 */
internal object DashAway {
    const val AWAY_MS = 10_000L

    fun answers(state: DashState): Boolean = when (state) {
        DashState.AUTHENTICATING, DashState.READY, DashState.STREAMING -> true
        DashState.IDLE, DashState.CONNECTING, DashState.ERROR -> false
    }

    /** Tells [tell] each change, for as long as the caller lives. */
    suspend fun follow(states: Flow<DashState>, awayMs: Long = AWAY_MS, tell: (away: Boolean) -> Unit) {
        var met = false
        states.map(::answers).distinctUntilChanged().collectLatest { here ->
            if (here) met = true else if (met) delay(awayMs)
            tell(!here && met)
        }
    }
}
