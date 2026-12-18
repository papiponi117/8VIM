package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import inc.flide.vim8.ime.keyboard.xpad.Keyboard
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Extra reach of the touch zone on each side, as a fraction of the circle diameter. */
data class ZoneReach(
    val left: Float = 0f,
    val right: Float = 0f,
    val up: Float = 0f,
    val down: Float = 0f
)

/** A straight segment, in window pixels. */
data class Segment(val start: Offset, val end: Offset)

/**
 * Pure geometry of the floating circle. All values are window pixels with y pointing down,
 * like Android touch coordinates.
 */
object CircleGeometry {
    const val MIN_ZONE_SIZE = 1.0f
    const val MAX_ZONE_SIZE = 3.0f
    const val MAX_ZONE_REACH = 2.0f

    /**
     * One radial tick per real sector boundary used by [Keyboard.Circle.getSectorOfPoint].
     *
     * Each tick lies on the boundary ray and sits just inside the rim: it ends [inset] pixels
     * inside the rim (so a round cap of that half-width does not stick out) and is
     * [lengthFraction] of the radius long.
     */
    fun ticks(centre: Offset, radius: Float, lengthFraction: Float, inset: Float): List<Segment> {
        val outer = (radius - inset).coerceAtLeast(0f)
        val inner = (outer - radius * lengthFraction).coerceAtLeast(0f)
        return Keyboard.Circle.SECTOR_BOUNDARY_ANGLES.map { angle ->
            Segment(pointAt(centre, angle, inner), pointAt(centre, angle, outer))
        }
    }

    /** Point at [distance] from [centre] along [angle] (radians, y up, like the gesture code). */
    fun pointAt(centre: Offset, angle: Double, distance: Float): Offset = Offset(
        x = centre.x + (distance * cos(angle)).toFloat(),
        y = centre.y - (distance * sin(angle)).toFloat()
    )

    /**
     * The square touch zone around the circle: [size] times the diameter, then extended by
     * [reach] on each side (each a fraction of the diameter).
     */
    fun touchZone(centre: Offset, radius: Float, size: Float, reach: ZoneReach): Rect {
        val diameter = radius * 2f
        val half = diameter * size.coerceIn(MIN_ZONE_SIZE, MAX_ZONE_SIZE) / 2f
        fun r(v: Float) = diameter * v.coerceIn(0f, MAX_ZONE_REACH)
        return Rect(
            left = centre.x - half - r(reach.left),
            top = centre.y - half - r(reach.up),
            right = centre.x + half + r(reach.right),
            bottom = centre.y + half + r(reach.down)
        )
    }

    fun isInsideCircle(point: Offset, centre: Offset, radius: Float): Boolean =
        (point - centre).getDistanceSquared() < radius * radius

    /**
     * Whether a touch that STARTS at [point] belongs to the keyboard. In [TouchMode.CIRCLE_ONLY]
     * only the circle takes touches; in [TouchMode.EXTENDED] the whole [zone] does.
     */
    fun acceptsDown(
        point: Offset,
        mode: TouchMode,
        centre: Offset,
        radius: Float,
        zone: Rect
    ): Boolean = when (mode) {
        TouchMode.CIRCLE_ONLY -> isInsideCircle(point, centre, radius)
        TouchMode.EXTENDED -> isInsideCircle(point, centre, radius) || zone.contains(point)
    }

    /**
     * Moves [centre] so that the whole circle (plus [margin]) lies inside [safe]. If [safe]
     * is too small on an axis, the circle is centred on that axis.
     */
    fun clampCentre(centre: Offset, radius: Float, safe: Rect, margin: Float = 0f): Offset {
        val reach = radius + margin
        fun axis(v: Float, lo: Float, hi: Float): Float =
            if (hi - lo < reach * 2f) (lo + hi) / 2f else v.coerceIn(lo + reach, hi - reach)
        return Offset(axis(centre.x, safe.left, safe.right), axis(centre.y, safe.top, safe.bottom))
    }

    /**
     * If the circle (plus [margin]) overlaps the [hinge], pushes it to the side of the hinge
     * where its centre is, then keeps it inside [safe].
     */
    fun avoidHinge(centre: Offset, radius: Float, hinge: Rect, safe: Rect, margin: Float): Offset {
        val reach = radius + margin
        val bounds = Rect(centre, reach)
        if (!bounds.overlaps(hinge)) return clampCentre(centre, radius, safe, margin)
        // Move to the hinge side the centre is on, and clamp within that side only.
        return if (hinge.height >= hinge.width) {
            val goLeft = centre.x < hinge.center.x
            val x = if (goLeft) hinge.left - reach else hinge.right + reach
            val side = if (goLeft) {
                safe.copy(right = min(safe.right, hinge.left))
            } else {
                safe.copy(left = max(safe.left, hinge.right))
            }
            clampCentre(Offset(x, centre.y), radius, side, margin)
        } else {
            val goUp = centre.y < hinge.center.y
            val y = if (goUp) hinge.top - reach else hinge.bottom + reach
            val side = if (goUp) {
                safe.copy(bottom = min(safe.bottom, hinge.top))
            } else {
                safe.copy(top = max(safe.top, hinge.bottom))
            }
            clampCentre(Offset(centre.x, y), radius, side, margin)
        }
    }

    /** Stores [centre] as fractions of [window], so it survives size changes. */
    fun toFraction(centre: Offset, window: Size): Offset =
        if (window.width <= 0f || window.height <= 0f) {
            Offset(0.5f, 0.5f)
        } else {
            Offset(centre.x / window.width, centre.y / window.height)
        }

    fun fromFraction(fraction: Offset, window: Size): Offset =
        Offset(fraction.x * window.width, fraction.y * window.height)
}

/** Which touches the floating circle takes. */
enum class TouchMode {
    /** Only the circle itself takes touches; everything else goes to the app. */
    CIRCLE_ONLY,

    /** The touch zone around the circle takes touches too, for strokes starting outside. */
    EXTENDED;

    fun toggled(): TouchMode = if (this == CIRCLE_ONLY) EXTENDED else CIRCLE_ONLY
}
