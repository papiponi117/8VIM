package inc.flide.vim8.ime.ui.circle

import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import inc.flide.vim8.ime.keyboard.xpad.TouchTraces
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe

class CircleTouchGateSpec : FunSpec({
    val centre = Offset(800f, 1900f)
    val radius = 150f

    fun CircleTouchGate.take(action: Int, point: Offset, mode: TouchMode, size: Float) = accept(
        action,
        point,
        mode,
        centre,
        radius,
        CircleGeometry.touchZone(centre, radius, size, ZoneReach())
    )

    val outside = Offset(centre.x - radius * 1.3f, centre.y)

    test("CIRCLE ONLY: a touch outside the circle is not consumed") {
        val gate = CircleTouchGate()
        val mode = TouchMode.CIRCLE_ONLY
        gate.take(MotionEvent.ACTION_DOWN, outside, mode, 3f) shouldBe false
        gate.take(MotionEvent.ACTION_MOVE, centre, mode, 3f) shouldBe false
        gate.take(MotionEvent.ACTION_UP, centre, mode, 3f) shouldBe false
    }

    test("EXTENDED: the same touch is consumed") {
        CircleTouchGate().take(MotionEvent.ACTION_DOWN, outside, TouchMode.EXTENDED, 3f) shouldBe
            true
    }

    test("a taken gesture is followed outside the zone until the finger goes up") {
        val gate = CircleTouchGate()
        val far = Offset(0f, 0f)
        val mode = TouchMode.CIRCLE_ONLY
        gate.take(MotionEvent.ACTION_DOWN, centre, mode, 1f) shouldBe true
        gate.take(MotionEvent.ACTION_MOVE, far, mode, 1f) shouldBe true
        gate.take(MotionEvent.ACTION_UP, far, mode, 1f) shouldBe true
        gate.isTracking shouldBe false
    }

    context("recorded number strokes that start outside the circle") {
        withData(
            nameFn = { "digit $it" },
            TouchTraces.digitStrokes.keys.toList()
        ) { digit ->
            // 1.0x zone, extended only on the side the stroke starts on.
            val zone = CircleGeometry.touchZone(centre, radius, 1f, TouchTraces.minimalReach(digit))
            val touches = TouchTraces.stroke(
                centre,
                radius,
                TouchTraces.digitStrokes.getValue(digit)
            )

            val extended = CircleTouchGate()
            val takenExtended = touches.map {
                extended.accept(it.action, it.position, TouchMode.EXTENDED, centre, radius, zone)
            }
            // Every event of the stroke reaches the keyboard...
            takenExtended.all { it } shouldBe true
            // ...including those outside the zone.
            touches.map { zone.contains(it.position) } shouldContain false

            val circleOnly = CircleTouchGate()
            val takenCircleOnly = touches.map {
                circleOnly.accept(
                    it.action,
                    it.position,
                    TouchMode.CIRCLE_ONLY,
                    centre,
                    radius,
                    zone
                )
            }
            // None of these strokes starts on the circle, so none reaches it in CIRCLE ONLY.
            takenCircleOnly.any { it } shouldBe false
        }

        test("left-start and right-start strokes are both covered") {
            TouchTraces.leftStartDigits.forEach { TouchTraces.digitStrokes.keys shouldContain it }
            TouchTraces.rightStartDigits.forEach { TouchTraces.digitStrokes.keys shouldContain it }
        }
    }
})
