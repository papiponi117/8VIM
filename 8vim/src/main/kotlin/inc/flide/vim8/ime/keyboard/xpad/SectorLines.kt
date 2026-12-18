package inc.flide.vim8.ime.keyboard.xpad

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.cos
import kotlin.math.sin

/** How the lines between the four sectors are drawn. */
enum class SectorLineStyle {
    /** One thin line colour, ending before the letters run out (8VIM's usual look). */
    PLAIN,

    /** A colour per line, each running from the circle to the edge of the keyboard. */
    FOUR_COLOURS
}

/** The four lines, in the order of [Keyboard.Circle.SECTOR_BOUNDARY_ANGLES]. */
enum class SectorCorner { TOP_RIGHT, TOP_LEFT, BOTTOM_LEFT, BOTTOM_RIGHT }

object SectorLines {
    data class Arm(val corner: SectorCorner, val start: Offset, val end: Offset)

    /**
     * The four lines from the rim of the circle outwards: to the edge of [bounds] when it is
     * given, otherwise [length] long.
     */
    fun arms(centre: Offset, radius: Float, bounds: Rect?, length: Float): List<Arm> =
        SectorCorner.entries.zip(Keyboard.Circle.SECTOR_BOUNDARY_ANGLES) { corner, angle ->
            val dx = cos(angle).toFloat()
            val dy = -sin(angle).toFloat()
            val reach = if (bounds != null) {
                distanceToEdge(centre, dx, dy, bounds)
            } else {
                radius + length
            }
            val end = (reach).coerceAtLeast(radius)
            Arm(
                corner,
                Offset(centre.x + dx * radius, centre.y + dy * radius),
                Offset(centre.x + dx * end, centre.y + dy * end)
            )
        }

    /** Distance from [from] along the unit direction ([dx], [dy]) to the edge of [rect]. */
    fun distanceToEdge(from: Offset, dx: Float, dy: Float, rect: Rect): Float {
        val tx = when {
            dx > 0f -> (rect.right - from.x) / dx
            dx < 0f -> (rect.left - from.x) / dx
            else -> Float.POSITIVE_INFINITY
        }
        val ty = when {
            dy > 0f -> (rect.bottom - from.y) / dy
            dy < 0f -> (rect.top - from.y) / dy
            else -> Float.POSITIVE_INFINITY
        }
        return minOf(tx, ty).coerceAtLeast(0f)
    }
}
