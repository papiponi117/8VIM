package inc.flide.vim8.ime.keyboard.xpad

import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import inc.flide.vim8.ime.ui.circle.ZoneReach
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * A recorded touch: the masked action, the position in window pixels and the event time.
 */
data class RecordedTouch(val action: Int, val x: Float, val y: Float, val time: Long) {
    val position: Offset get() = Offset(x, y)

    /**
     * The touch as a [MotionEvent]. One mock is reused for every touch, because a mock per
     * sample (thousands per spec) fills the test JVM's heap. The keyboard reads an event
     * straight away and never keeps it, so this is safe.
     */
    fun toMotionEvent(): MotionEvent = ReplayedEvent.show(this)
}

private object ReplayedEvent {
    private var current = RecordedTouch(MotionEvent.ACTION_CANCEL, 0f, 0f, 0L)
    private var sinceClear = 0

    private val event: MotionEvent = mockk {
        every { actionMasked } answers { current.action }
        every { action } answers { current.action }
        every { x } answers { current.x }
        every { y } answers { current.y }
        every { eventTime } answers { current.time }
    }

    fun show(touch: RecordedTouch): MotionEvent {
        current = touch
        // Calls on mocks are recorded for verify(); nobody verifies these, so drop them.
        if (++sinceClear >= CLEAR_EVERY) {
            sinceClear = 0
            clearAllMocks(answers = false, recordedCalls = true, childMocks = false)
        }
        return event
    }

    private const val CLEAR_EVERY = 500
}

/**
 * Builds recorded strokes in "circle units": positions are given relative to a circle centre
 * as multiples of its radius, with y pointing UP like on a math plot. This keeps a stroke
 * valid for any circle size and position, so the same recording can be replayed against the
 * classic keyboard and against the floating circle.
 */
object TouchTraces {
    /** Pixels between two recorded ACTION_MOVE samples. */
    private const val STEP_PX = 6f

    /** Point at [angleDeg] (0 = right, 90 = up) and [distance] radii from the centre. */
    fun polar(angleDeg: Double, distance: Double): Offset {
        val rad = Math.toRadians(angleDeg)
        return Offset((distance * cos(rad)).toFloat(), (distance * sin(rad)).toFloat())
    }

    val CENTRE = Offset.Zero

    /**
     * Records a stroke going straight through [waypoints] (circle units), starting with
     * ACTION_DOWN at the first one and ending with ACTION_UP at the last one.
     */
    fun stroke(
        centre: Offset,
        radius: Float,
        waypoints: List<Offset>,
        startTime: Long = 1_000L,
        msPerSample: Long = 8L
    ): List<RecordedTouch> {
        val pixels = waypoints.map { Offset(centre.x + it.x * radius, centre.y - it.y * radius) }
        var time = startTime
        val events = mutableListOf(
            RecordedTouch(MotionEvent.ACTION_DOWN, pixels.first().x, pixels.first().y, time)
        )
        for ((from, to) in pixels.zipWithNext()) {
            val steps = max(1, (hypot(to.x - from.x, to.y - from.y) / STEP_PX).toInt())
            for (i in 1..steps) {
                val f = i.toFloat() / steps
                time += msPerSample
                events += RecordedTouch(
                    MotionEvent.ACTION_MOVE,
                    from.x + (to.x - from.x) * f,
                    from.y + (to.y - from.y) * f,
                    time
                )
            }
        }
        val last = pixels.last()
        events += RecordedTouch(MotionEvent.ACTION_UP, last.x, last.y, time + msPerSample)
        return events
    }

    /** Waypoints of an arc around the centre at [distance] radii, from [fromDeg] to [toDeg]. */
    fun arc(
        fromDeg: Double,
        toDeg: Double,
        distance: Double,
        stepDeg: Double = 10.0
    ): List<Offset> {
        val count = max(1, (kotlin.math.abs(toDeg - fromDeg) / stepDeg).toInt())
        return (0..count).map { polar(fromDeg + (toDeg - fromDeg) * it / count, distance) }
    }

    // Reusable positions, all OUTSIDE the circle except CENTRE.
    private val leftStart = polar(180.0, 1.6)
    private val rightStart = polar(0.0, 1.6)
    private val upperLeft = polar(125.0, 1.7)
    private val upperRight = polar(55.0, 1.7)
    private val top = polar(90.0, 1.6)
    private val bottom = polar(270.0, 1.6)
    private val lowerLeft = polar(200.0, 1.7)
    private val lowerRight = polar(340.0, 1.7)

    /**
     * Strokes for the digits of the user's "Canumeral" layout. Left-start strokes (1, 2, 3)
     * and right-start strokes (5) begin OUTSIDE the circle beside it; the others begin
     * OUTSIDE above it.
     */
    val digitStrokes: Map<String, List<Offset>> = linkedMapOf(
        // top, left, bottom, right, top — a loop around the outside of the circle
        "0" to arc(80.0, 440.0, 1.6),
        // left, top, inside, bottom
        "1" to listOf(leftStart, upperLeft, CENTRE, bottom),
        // left, top, inside, bottom, right
        "2" to listOf(leftStart, upperLeft, CENTRE, bottom, lowerRight),
        // left, top, inside, top, right
        "3" to listOf(leftStart, upperLeft, CENTRE, top, rightStart),
        // top, inside, bottom, right
        "4" to listOf(top, CENTRE, bottom, lowerRight),
        // right, top, inside, bottom, left
        "5" to listOf(rightStart, upperRight, CENTRE, bottom, lowerLeft),
        // top, inside, bottom, right, inside, bottom
        "6" to listOf(top, CENTRE, bottom, lowerRight, polar(300.0, 0.3), bottom),
        // top, inside, bottom
        "7" to listOf(top, CENTRE, bottom),
        // top, inside, bottom, inside
        "8" to listOf(top, CENTRE, bottom, polar(270.0, 0.3)),
        // top, inside, bottom, left
        "9" to listOf(top, CENTRE, bottom, lowerLeft)
    )

    /**
     * The smallest per-side reach (fraction of the diameter, on a 1.0x zone) that still holds
     * the first point of [digit]'s stroke, plus a small margin. Only the side(s) the stroke
     * starts on are extended.
     */
    fun minimalReach(digit: String): ZoneReach {
        val start = digitStrokes.getValue(digit).first()
        fun reach(distance: Float) = ((distance - 1f) / 2f + 0.05f).coerceAtLeast(0f)
        return ZoneReach(
            left = reach(-start.x),
            right = reach(start.x),
            up = reach(start.y),
            down = reach(-start.y)
        )
    }

    /** The digits whose stroke starts beside the circle (left or right), per side. */
    val leftStartDigits = listOf("1", "2", "3")
    val rightStartDigits = listOf("5")
}
