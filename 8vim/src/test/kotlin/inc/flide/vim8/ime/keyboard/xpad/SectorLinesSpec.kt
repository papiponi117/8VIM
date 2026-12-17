package inc.flide.vim8.ime.keyboard.xpad

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe

class SectorLinesSpec : FunSpec({
    val centre = Offset(500f, 300f)
    val bounds = Rect(0f, 0f, 1000f, 600f)

    fun arm(corner: SectorCorner, rect: Rect? = bounds) =
        SectorLines.arms(centre, radius = 50f, bounds = rect, length = 100f)
            .single { it.corner == corner }

    test("there is one line per corner") {
        SectorLines.arms(centre, 50f, bounds, 100f).map { it.corner }.toSet() shouldBe
            SectorCorner.entries.toSet()
    }

    test("lines start on the rim and point to their corner") {
        val topLeft = arm(SectorCorner.TOP_LEFT)
        (topLeft.start - centre).getDistance() shouldBe (50f plusOrMinus 0.01f)
        (topLeft.end.x < centre.x && topLeft.end.y < centre.y) shouldBe true
        val bottomRight = arm(SectorCorner.BOTTOM_RIGHT)
        (bottomRight.end.x > centre.x && bottomRight.end.y > centre.y) shouldBe true
        val topRight = arm(SectorCorner.TOP_RIGHT)
        (topRight.end.x > centre.x && topRight.end.y < centre.y) shouldBe true
        val bottomLeft = arm(SectorCorner.BOTTOM_LEFT)
        (bottomLeft.end.x < centre.x && bottomLeft.end.y > centre.y) shouldBe true
    }

    test("with bounds, lines reach the nearest edge") {
        // The keyboard is wider than tall, so the diagonals hit the top and bottom edges.
        arm(SectorCorner.TOP_LEFT).end.y shouldBe (0f plusOrMinus 0.01f)
        arm(SectorCorner.BOTTOM_RIGHT).end.y shouldBe (600f plusOrMinus 0.01f)
    }

    test("without bounds, lines are the given length beyond the rim") {
        val line = arm(SectorCorner.TOP_RIGHT, rect = null)
        (line.end - line.start).getDistance() shouldBe (100f plusOrMinus 0.01f)
    }

    test("distance to the edge along a diagonal") {
        val d = 1f / kotlin.math.sqrt(2f)
        SectorLines.distanceToEdge(Offset(100f, 100f), d, d, Rect(0f, 0f, 400f, 200f)) shouldBe
            (141.42f plusOrMinus 0.01f)
    }
})
