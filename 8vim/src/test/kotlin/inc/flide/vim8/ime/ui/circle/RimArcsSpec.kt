package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset
import inc.flide.vim8.ime.keyboard.xpad.Keyboard
import inc.flide.vim8.ime.layout.models.FingerPosition
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.math.cos
import kotlin.math.sin

class RimArcsSpec : FunSpec({
    test("four arcs, one per sector, each 90 degrees less the gap") {
        val arcs = RimArcs.arcs(gap = 6f)
        arcs.map { it.sector } shouldBe RimSector.entries
        arcs.forEach { it.sweepAngle shouldBe 84f }
    }

    test("with no gap the arcs close the whole rim without overlapping") {
        val arcs = RimArcs.arcs(gap = 0f).sortedBy { it.startAngle }
        arcs.zipWithNext().forEach { (a, b) -> (a.startAngle + a.sweepAngle) shouldBe b.startAngle }
        arcs.sumOf { it.sweepAngle.toDouble() } shouldBe 360.0
    }

    test("each arc lies over the sector the gesture code reads there") {
        val circle = Keyboard.Circle().apply {
            centre = Offset(100f, 100f)
            radius = 50f
        }
        val expected = mapOf(
            RimSector.RIGHT to FingerPosition.RIGHT,
            RimSector.TOP to FingerPosition.TOP,
            RimSector.LEFT to FingerPosition.LEFT,
            RimSector.BOTTOM to FingerPosition.BOTTOM
        )
        for (arc in RimArcs.arcs(gap = 6f)) {
            // Middle of the arc on screen (drawArc angles are clockwise, y down).
            val mid = Math.toRadians((arc.startAngle + arc.sweepAngle / 2f).toDouble())
            val point = Offset(
                100f + 80f * cos(mid).toFloat(),
                100f + 80f * sin(mid).toFloat()
            )
            circle.getSectorOfPoint(point) shouldBe expected.getValue(arc.sector)
        }
    }
})
