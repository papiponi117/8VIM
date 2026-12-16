package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import inc.flide.vim8.ime.keyboard.xpad.Keyboard
import inc.flide.vim8.ime.layout.models.FingerPosition
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.plusOrMinus as doublePlusOrMinus
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.float
import io.kotest.property.checkAll
import kotlin.math.atan2
import kotlin.math.hypot

class CircleGeometrySpec : FunSpec({
    val arbCoord = Arb.float(min = 0f, max = 2000f, includeNonFiniteEdgeCases = false)
    val arbRadius = Arb.float(min = 20f, max = 600f, includeNonFiniteEdgeCases = false)

    fun angleOf(point: Offset, centre: Offset): Double {
        val a = atan2((centre.y - point.y).toDouble(), (point.x - centre.x).toDouble())
        return if (a < 0) a + Math.PI * 2 else a
    }

    context("sector ticks") {
        test("there are exactly 4 boundaries, on the diagonals") {
            Keyboard.Circle.SECTOR_BOUNDARY_ANGLES.map { Math.toDegrees(it) } shouldBe
                listOf(45.0, 135.0, 225.0, 315.0)
        }

        test("each tick lies on a line where the real gesture code changes sector") {
            checkAll(arbCoord, arbCoord, arbRadius) { x, y, radius ->
                val centre = Offset(x, y)
                val circle = Keyboard.Circle(centre, radius)
                val ticks = CircleGeometry.ticks(centre, radius, 0.14f, 1f)
                ticks shouldHaveSize 4
                for (tick in ticks) {
                    val mid = Offset(
                        (tick.start.x + tick.end.x) / 2f,
                        (tick.start.y + tick.end.y) / 2f
                    )
                    val angle = angleOf(mid, centre)
                    val outside = radius * 1.5f
                    val before = CircleGeometry.pointAt(
                        centre,
                        angle - Math.toRadians(1.0),
                        outside
                    )
                    val after = CircleGeometry.pointAt(centre, angle + Math.toRadians(1.0), outside)
                    circle.getSectorOfPoint(before) shouldNotBe circle.getSectorOfPoint(after)
                    angleOf(tick.start, centre) shouldBe (angle doublePlusOrMinus 1e-3)
                    angleOf(tick.end, centre) shouldBe (angle doublePlusOrMinus 1e-3)
                }
            }
        }

        test("ticks sit just inside the rim and scale with the circle") {
            checkAll(arbCoord, arbCoord, arbRadius) { x, y, radius ->
                val centre = Offset(x, y)
                for (tick in CircleGeometry.ticks(centre, radius, 0.14f, 1f)) {
                    val outer = hypot(tick.end.x - centre.x, tick.end.y - centre.y)
                    val inner = hypot(tick.start.x - centre.x, tick.start.y - centre.y)
                    outer shouldBe ((radius - 1f) plusOrMinus 0.05f)
                    (outer - inner) shouldBe ((radius * 0.14f) plusOrMinus 0.05f)
                }
            }
        }

        test("ticks are in the expected screen corners") {
            val c = Offset(100f, 100f)
            val positions = CircleGeometry.ticks(c, 50f, 0.14f, 1f).map { it.end }
            // y grows downwards on screen: 45° is upper-right, 135° upper-left, ...
            (positions[0].x > c.x && positions[0].y < c.y) shouldBe true
            (positions[1].x < c.x && positions[1].y < c.y) shouldBe true
            (positions[2].x < c.x && positions[2].y > c.y) shouldBe true
            (positions[3].x > c.x && positions[3].y > c.y) shouldBe true
        }

        test("the circle at a tick's angle± is the documented sector") {
            val c = Offset(0f, 0f)
            val circle = Keyboard.Circle(c, 10f)
            circle.getSectorOfPoint(CircleGeometry.pointAt(c, Math.toRadians(44.0), 20f)) shouldBe
                FingerPosition.RIGHT
            circle.getSectorOfPoint(CircleGeometry.pointAt(c, Math.toRadians(46.0), 20f)) shouldBe
                FingerPosition.TOP
        }
    }

    context("touch zone") {
        val centre = Offset(500f, 500f)
        val radius = 100f

        test("size is a multiple of the diameter") {
            CircleGeometry.touchZone(centre, radius, 1.5f, ZoneReach()) shouldBe
                Rect(350f, 350f, 650f, 650f)
        }

        test("size is limited to 1.0x..3.0x") {
            CircleGeometry.touchZone(centre, radius, 0.2f, ZoneReach()) shouldBe
                Rect(400f, 400f, 600f, 600f)
            CircleGeometry.touchZone(centre, radius, 9f, ZoneReach()) shouldBe
                Rect(200f, 200f, 800f, 800f)
        }

        test("reach extends only the chosen sides") {
            CircleGeometry.touchZone(
                centre,
                radius,
                1f,
                ZoneReach(left = 0.5f, right = 1f)
            ) shouldBe Rect(300f, 400f, 800f, 600f)
        }

        test("CIRCLE ONLY: a touch outside the circle is not taken") {
            val zone = CircleGeometry.touchZone(centre, radius, 3f, ZoneReach())
            val outside = Offset(500f - 150f, 500f)
            val mode = TouchMode.CIRCLE_ONLY
            CircleGeometry.acceptsDown(outside, mode, centre, radius, zone) shouldBe false
            CircleGeometry.acceptsDown(centre, mode, centre, radius, zone) shouldBe true
        }

        test("EXTENDED: a touch in the zone is taken, outside the zone is not") {
            val zone = CircleGeometry.touchZone(centre, radius, 2f, ZoneReach())
            CircleGeometry.acceptsDown(
                Offset(350f, 500f),
                TouchMode.EXTENDED,
                centre,
                radius,
                zone
            ) shouldBe true
            CircleGeometry.acceptsDown(
                Offset(250f, 500f),
                TouchMode.EXTENDED,
                centre,
                radius,
                zone
            ) shouldBe false
        }
    }

    context("placement") {
        val safe = Rect(0f, 100f, 1000f, 2000f)

        test("clamping keeps the whole circle inside the safe area") {
            CircleGeometry.clampCentre(Offset(-50f, 50f), 80f, safe, 10f) shouldBe
                Offset(90f, 190f)
            CircleGeometry.clampCentre(Offset(500f, 500f), 80f, safe, 10f) shouldBe
                Offset(500f, 500f)
        }

        test("a safe area smaller than the circle centres it") {
            CircleGeometry.clampCentre(Offset(0f, 0f), 80f, Rect(0f, 0f, 100f, 1000f)) shouldBe
                Offset(50f, 80f)
        }

        test("circle overlapping a vertical hinge moves to its own side") {
            val hinge = Rect(495f, 100f, 505f, 2000f)
            CircleGeometry.avoidHinge(Offset(480f, 900f), 80f, hinge, safe, 10f) shouldBe
                Offset(405f, 900f)
            CircleGeometry.avoidHinge(Offset(520f, 900f), 80f, hinge, safe, 10f) shouldBe
                Offset(595f, 900f)
        }

        test("circle overlapping a horizontal hinge moves above or below it") {
            val hinge = Rect(0f, 995f, 1000f, 1005f)
            CircleGeometry.avoidHinge(Offset(500f, 990f), 80f, hinge, safe, 10f) shouldBe
                Offset(500f, 905f)
        }

        test("a circle away from the hinge stays where it is") {
            val hinge = Rect(495f, 100f, 505f, 2000f)
            CircleGeometry.avoidHinge(Offset(200f, 900f), 80f, hinge, safe, 10f) shouldBe
                Offset(200f, 900f)
        }

        test("positions round-trip through window fractions") {
            val window = Size(1080f, 2400f)
            val p = Offset(270f, 1800f)
            CircleGeometry.toFraction(p, window) shouldBe Offset(0.25f, 0.75f)
            CircleGeometry.fromFraction(Offset(0.25f, 0.75f), window) shouldBe p
        }
    }

    test("touch mode toggles") {
        TouchMode.CIRCLE_ONLY.toggled() shouldBe TouchMode.EXTENDED
        TouchMode.EXTENDED.toggled() shouldBe TouchMode.CIRCLE_ONLY
    }
})
