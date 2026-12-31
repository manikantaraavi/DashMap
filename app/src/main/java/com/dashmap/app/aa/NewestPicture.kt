package com.dashmap.app.aa

/**
 * Which decoded pictures are shown: Android Auto sends 30 a second whatever is asked of it, and the dash takes 4. The newest is kept and shown every [gapMs]; one
 * that a newer replaces is thrown away unseen, which spares the graphics chip. The last one of all is always shown, so a map that stops moving is right.
 * A picture is its decoder's buffer number; [show] gives the buffer back, drawn or not. The output thread's only.
 */
internal class NewestPicture(private val gapMs: Long = GAP_MS, private val show: (buffer: Int, drawn: Boolean) -> Unit) {
    private var kept = NONE
    private var shownAt = Long.MIN_VALUE / 2

    fun take(buffer: Int, now: Long) {
        val older = kept
        kept = buffer
        if (older != NONE) show(older, false)
        tick(now)
    }

    /** Shows the kept picture when its time has come. */
    fun tick(now: Long) {
        if (kept == NONE || now - shownAt < gapMs) return
        val buffer = kept
        kept = NONE
        shownAt = now
        show(buffer, true)
    }

    /** How long the decoder may be waited for, at most [most]: not past the kept picture's time. */
    fun waitMs(now: Long, most: Long): Long = if (kept == NONE) most else (shownAt + gapMs - now).coerceIn(0L, most)

    /** The decoder is another one, or failed: its buffer is no longer ours to give back. */
    fun forget() {
        kept = NONE
    }

    companion object {
        const val GAP_MS = 100L
        private const val NONE = -1
    }
}
