package com.dashmap.app.ui.components

/**
 * A press that has to be held: it fills while held and drains when let go, so a stray touch on a ride does nothing. Counted in real milliseconds and not as
 * an animation: with "remove animations" on, Android ends every animation at once, and a tap would then be a whole hold.
 */
object HoldToStop {
    const val HOLD_MS = 700f
    const val DRAIN_MS = 220f

    /** How full it is after [ms] more, from [now] (0 to 1). */
    fun next(now: Float, held: Boolean, ms: Float): Float = (now + if (held) ms / HOLD_MS else -ms / DRAIN_MS).coerceIn(0f, 1f)
}
