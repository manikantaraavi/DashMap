package com.dashmap.app.service

import com.dashmap.app.aa.NavGuidance
import kotlinx.coroutines.delay

/**
 * The saver map: Android Auto draws 30 pictures a second whatever it is asked, but stops and starts at once with its video focus, so on a long stretch it draws for
 * [DRAW_MS] in every [DRAW_MS] + [REST_MS] (measured on 24/12/2026: a third less work for the phone). The map on the dash is then up to that old; the turn and its
 * distance do not come from the picture and go on. A turn must not be missed: whenever anything is not known, or a turn is near, the map is live.
 */
internal object MapRest {
    const val DRAW_MS = 500L
    const val REST_MS = 4_500L

    /** Live within this distance of the turn, or this time of it at the speed of now. */
    const val LIVE_METERS = 3_000
    const val LIVE_SECONDS = 120

    /** Live for this long after a turn, a new route or a joystick press. */
    const val LIVE_AFTER_MS = 20_000L

    /** Turn data older than this is not trusted. */
    const val STALE_MS = 15_000L
    private const val LOOK_MS = 250L
    private const val KMH_PER_M_S = 3.6

    /** Debug builds' bench only: a rhythm by hand, whatever the road says. */
    @Volatile var benchDrawMs = 0L
    @Volatile var benchRestMs = 0L

    /** A turn's distance only goes down on the way to it: more by this is another turn, or another route. */
    private const val NEW_TURN_METERS = 100

    /** What the road says now. Its calls come from one place at a time. */
    class Road {
        private var meters = -1
        private var heardAtMs = NEVER
        private var changedAtMs = NEVER
        private var steer = -1

        @Synchronized
        fun onGuidance(g: NavGuidance, nowMs: Long) {
            val now = if (g.active && !g.rerouting) g.distanceToManeuverMeters else -1
            if (now < 0 || meters < 0 || now > meters + NEW_TURN_METERS || g.maneuverType != steer) changedAtMs = nowMs
            meters = now
            steer = g.maneuverType
            heardAtMs = nowMs
        }

        @Synchronized
        fun mayRest(kmh: Double?, lastPressMs: Long, nowMs: Long): Boolean {
            if (meters < 0 || kmh == null || nowMs - heardAtMs > STALE_MS) return false
            if (nowMs - changedAtMs < LIVE_AFTER_MS || nowMs - lastPressMs < LIVE_AFTER_MS) return false
            return meters >= maxOf(LIVE_METERS.toDouble(), kmh / KMH_PER_M_S * LIVE_SECONDS)
        }
    }

    const val NEVER = Long.MIN_VALUE / 2

    /** [mayRest] is asked four times a second: the map is live again within that of anything that changes. */
    suspend fun run(mayRest: () -> Boolean, rest: (Boolean) -> Unit) {
        while (true) {
            val bench = benchRestMs > 0
            if (!bench && !mayRest()) {
                rest(false)
                delay(LOOK_MS)
                continue
            }
            rest(true)
            var left = if (bench) benchRestMs else REST_MS
            while (left > 0 && (bench || mayRest())) {
                delay(minOf(LOOK_MS, left))
                left -= LOOK_MS
            }
            rest(false)
            delay(if (bench) benchDrawMs else DRAW_MS)
        }
    }
}
