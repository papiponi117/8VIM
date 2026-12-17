package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/**
 * Where the suggestion chips sit next to the floating circle.
 *
 * The chips go on the chosen [CircleChipSide], [gap] pixels from the circle's edge and
 * kept inside [safe]. When that side has no room they go on the opposite side (above
 * becomes below, left becomes right and back), so they never cover the circle.
 */
object CircleChipPlacement {
    fun place(
        centre: Offset,
        radius: Float,
        side: CircleChipSide,
        chips: Size,
        gap: Float,
        safe: Rect
    ): Rect {
        val topLeft = when (side) {
            CircleChipSide.ABOVE -> {
                val x = clamp(centre.x - chips.width / 2f, safe.left, safe.right - chips.width)
                val above = centre.y - radius - gap - chips.height
                val y = if (above >= safe.top) above else centre.y + radius + gap
                Offset(x, y)
            }
            CircleChipSide.LEFT, CircleChipSide.RIGHT -> {
                val left = centre.x - radius - gap - chips.width
                val right = centre.x + radius + gap
                val fitsLeft = left >= safe.left
                val fitsRight = right + chips.width <= safe.right
                val x = when {
                    side == CircleChipSide.LEFT && fitsLeft -> left
                    side == CircleChipSide.RIGHT && fitsRight -> right
                    fitsLeft -> left
                    else -> right
                }
                val y = clamp(centre.y - chips.height / 2f, safe.top, safe.bottom - chips.height)
                Offset(x, y)
            }
        }
        return Rect(topLeft, chips)
    }

    /** Like coerceIn, but a range that is too small keeps the lower bound. */
    private fun clamp(value: Float, min: Float, max: Float): Float =
        value.coerceAtMost(max).coerceAtLeast(min)
}
