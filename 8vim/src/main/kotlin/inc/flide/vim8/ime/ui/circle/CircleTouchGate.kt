package inc.flide.vim8.ime.ui.circle

import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * Decides which touches reach the floating circle. It never changes how a gesture is read;
 * it only chooses which gestures the keyboard sees at all.
 *
 * - A gesture is taken or refused when it STARTS (ACTION_DOWN): in [TouchMode.CIRCLE_ONLY]
 *   only on the circle, in [TouchMode.EXTENDED] anywhere in the touch zone.
 * - Once taken, every following event of that gesture is taken too, even far outside the
 *   zone, until the finger goes up. A refused gesture is never seen by the keyboard.
 *
 * The same rule is given to the system as the window's touchable region (see
 * `Vim8ImeService.onComputeInsets`), so refused touches go to the app below. This gate is
 * the second line: it covers the moment before the system has applied a new region.
 */
class CircleTouchGate {
    private var tracking = false

    val isTracking: Boolean get() = tracking

    /** @return true when the keyboard must handle this event. */
    fun accept(
        action: Int,
        point: Offset,
        mode: TouchMode,
        centre: Offset,
        radius: Float,
        zone: Rect
    ): Boolean = when (action) {
        MotionEvent.ACTION_DOWN -> {
            tracking = CircleGeometry.acceptsDown(point, mode, centre, radius, zone)
            tracking
        }

        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
            val wasTracking = tracking
            tracking = false
            wasTracking
        }

        else -> tracking
    }

    fun reset() {
        tracking = false
    }
}
