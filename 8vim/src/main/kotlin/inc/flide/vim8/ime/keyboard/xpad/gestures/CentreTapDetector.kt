package inc.flide.vim8.ime.keyboard.xpad.gestures

/**
 * Detects taps and long presses on the centre of the circle for the floating circle.
 *
 * A single tap on the circle normally types a space at once (the layout maps
 * `inside_circle, no_touch`). To let a double (or triple) tap switch the touch zone WITHOUT
 * typing anything, a centre tap is held back for [Config.multiTapTimeoutMs]:
 * - if enough taps follow in time, the zone toggles and nothing is typed;
 * - otherwise every held tap is typed, unchanged, when the timeout expires;
 * - a held tap is also typed immediately when the next stroke starts outside the circle or
 *   leaves it, so normal typing never waits for the timeout and keeps its order.
 *
 * Holding the finger still on the centre for [Config.longPressMs] opens the menu and types
 * nothing.
 *
 * All methods are thread safe: the timers run off the touch thread.
 */
class CentreTapDetector(
    private val config: () -> Config,
    private val scheduler: Scheduler,
    private val listener: Listener
) {
    /**
     * @property tapsToToggle taps that toggle the zone, or null when the toggle is off.
     * @property multiTapTimeoutMs longest pause between two taps of one multi-tap.
     * @property longPressMs hold time that opens the menu, or null when it is off.
     */
    data class Config(
        val tapsToToggle: Int?,
        val multiTapTimeoutMs: Long,
        val longPressMs: Long?
    )

    fun interface Cancellable {
        fun cancel()
    }

    fun interface Scheduler {
        fun schedule(delayMs: Long, block: () -> Unit): Cancellable
    }

    interface Listener {
        /** Types what one plain centre tap types in the layout. */
        fun onHeldTap()
        fun onToggleZone()
        fun onLongPressMenu()
    }

    private val lock = Any()
    private var heldTaps = 0
    private var lastTapUpTime = 0L
    private var flushTask: Cancellable? = null
    private var menuTask: Cancellable? = null
    private var menuOpened = false

    /** Number of taps currently held back (for tests and the indicator). */
    val pendingTaps: Int get() = synchronized(lock) { heldTaps }

    fun onDown(time: Long, insideCircle: Boolean) {
        synchronized(lock) {
            val cfg = config()
            if (heldTaps > 0 && (!insideCircle || time - lastTapUpTime > cfg.multiTapTimeoutMs)) {
                flushLocked()
            }
            menuOpened = false
            menuTask?.cancel()
            menuTask = null
            val longPressMs = cfg.longPressMs
            if (insideCircle && longPressMs != null) {
                menuTask = scheduler.schedule(longPressMs) { fireMenu() }
            }
        }
    }

    /** The finger left the place it went down on: this is a stroke, not a tap. */
    fun onStrokeStarted() {
        synchronized(lock) {
            cancelMenuLocked()
            flushLocked()
        }
    }

    /**
     * The finger went up on the circle without moving out of it.
     * @return true when the tap was taken here and the caller must NOT type it.
     */
    fun onCentreTapUp(time: Long): Boolean {
        synchronized(lock) {
            cancelMenuLocked()
            if (menuOpened) {
                menuOpened = false
                return true
            }
            val taps = config().tapsToToggle
            if (taps == null) {
                flushLocked()
                return false
            }
            heldTaps++
            lastTapUpTime = time
            flushTask?.cancel()
            if (heldTaps >= taps) {
                heldTaps = 0
                flushTask = null
                listener.onToggleZone()
                return true
            }
            flushTask = scheduler.schedule(config().multiTapTimeoutMs) {
                synchronized(lock) { flushLocked() }
            }
            return true
        }
    }

    /** Any other up or cancel: stop waiting for the long press, keep typed order. */
    fun onOtherEnd() {
        synchronized(lock) {
            cancelMenuLocked()
            menuOpened = false
            flushLocked()
        }
    }

    /** Types every held tap now. */
    fun flush() {
        synchronized(lock) { flushLocked() }
    }

    private fun fireMenu() {
        synchronized(lock) {
            menuTask = null
            flushLocked()
            menuOpened = true
        }
        listener.onLongPressMenu()
    }

    private fun cancelMenuLocked() {
        menuTask?.cancel()
        menuTask = null
    }

    private fun flushLocked() {
        flushTask?.cancel()
        flushTask = null
        val count = heldTaps
        heldTaps = 0
        repeat(count) { listener.onHeldTap() }
    }
}
