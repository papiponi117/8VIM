package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/**
 * Where the circle goes, given the window and the settings. Pure, all values in pixels.
 *
 * @property window size of the keyboard window (the whole screen area it can draw on).
 * @property safe part of [window] free of system bars, cutouts and system gesture areas.
 * @property hinges folds or hinges to keep the circle off, in window coordinates.
 * @property freeFraction the saved free position for the current posture, if any.
 * @property keepFieldAbove in free placement, make the app give up the screen below the
 *   circle too, so its text field moves above the circle.
 */
data class CirclePlanInput(
    val window: Size,
    val safe: Rect,
    val radius: Float,
    val margin: Float,
    val placement: CirclePlacement,
    val handedness: CircleHandedness,
    val freeFraction: Offset?,
    val hinges: List<Rect> = emptyList(),
    val keepFieldAbove: Boolean = true
)

object CirclePlan {
    /** Centre of the circle. Always fully inside [CirclePlanInput.safe] and off any hinge. */
    fun centre(input: CirclePlanInput): Offset = with(input) {
        val wanted = when (placement) {
            CirclePlacement.DOCKED -> docked(this)
            CirclePlacement.FREE ->
                freeFraction
                    ?.let { CircleGeometry.fromFraction(it, window) }
                    ?: docked(this)
        }
        hinges.fold(CircleGeometry.clampCentre(wanted, radius, safe, margin)) { centre, hinge ->
            CircleGeometry.avoidHinge(centre, radius, hinge, safe, margin)
        }
    }

    /** Share of the window height the app always keeps when a free circle pushes it up. */
    const val MIN_APP_SHARE = 0.4f

    /**
     * Top of the area the app must give up, like a normal (but shorter) keyboard: the app
     * resizes or pans so its text field ends above the circle.
     *
     * Docked, that is always the strip that holds the circle. Free, the same happens while
     * [CirclePlanInput.keepFieldAbove] is on and the app keeps at least [MIN_APP_SHARE] of
     * the window; a circle higher up (or the setting off) overlays the app instead, and the
     * app keeps the whole screen.
     */
    fun contentTop(input: CirclePlanInput, centre: Offset): Float {
        val top = (centre.y - input.radius - input.margin).coerceAtLeast(0f)
        return when {
            input.placement == CirclePlacement.DOCKED -> top
            !input.keepFieldAbove -> input.window.height
            top >= input.window.height * MIN_APP_SHARE -> top
            else -> input.window.height
        }
    }

    private fun docked(input: CirclePlanInput): Offset = with(input) {
        val reach = radius + margin
        val x = when (handedness) {
            CircleHandedness.CENTER -> (safe.left + safe.right) / 2f
            CircleHandedness.RIGHT -> safe.right - reach
            CircleHandedness.LEFT -> safe.left + reach
        }
        Offset(x, safe.bottom - reach)
    }

    /**
     * Posture key used to keep one free position per posture: width class (as in the window
     * size classes) and orientation, e.g. "compact-portrait" for a phone or a folded
     * foldable's cover screen, "medium-portrait" for an unfolded foldable.
     */
    fun postureKey(widthDp: Float, heightDp: Float): String {
        val widthClass = when {
            widthDp < 600f -> "compact"
            widthDp < 840f -> "medium"
            else -> "expanded"
        }
        val orientation = if (heightDp >= widthDp) "portrait" else "landscape"
        return "$widthClass-$orientation"
    }
}
