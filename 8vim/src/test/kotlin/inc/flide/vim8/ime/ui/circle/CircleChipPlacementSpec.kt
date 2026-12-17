package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class CircleChipPlacementSpec : FunSpec({
    val safe = Rect(0f, 0f, 1000f, 2000f)
    val row = Size(300f, 40f)
    val column = Size(120f, 140f)

    fun place(centre: Offset, side: CircleChipSide, chips: Size) =
        CircleChipPlacement.place(centre, radius = 100f, side, chips, gap = 10f, safe = safe)

    test("above: centred over the circle, clear of its edge") {
        place(Offset(500f, 1000f), CircleChipSide.ABOVE, row) shouldBe
            Rect(350f, 850f, 650f, 890f)
    }

    test("above: no room at the top puts the chips below the circle") {
        place(Offset(500f, 120f), CircleChipSide.ABOVE, row) shouldBe
            Rect(350f, 230f, 650f, 270f)
    }

    test("above: stays inside the screen sideways") {
        place(Offset(100f, 1000f), CircleChipSide.ABOVE, row).left shouldBe 0f
        place(Offset(950f, 1000f), CircleChipSide.ABOVE, row).right shouldBe 1000f
    }

    test("left: beside the circle, vertically centred") {
        place(Offset(500f, 1000f), CircleChipSide.LEFT, column) shouldBe
            Rect(270f, 930f, 390f, 1070f)
    }

    test("right: beside the circle") {
        place(Offset(500f, 1000f), CircleChipSide.RIGHT, column) shouldBe
            Rect(610f, 930f, 730f, 1070f)
    }

    test("a side without room flips to the other side") {
        place(Offset(150f, 1000f), CircleChipSide.LEFT, column).left shouldBe 260f
        place(Offset(850f, 1000f), CircleChipSide.RIGHT, column).right shouldBe 740f
    }

    test("the chips never overlap the circle") {
        val centre = Offset(500f, 1000f)
        for (side in CircleChipSide.entries) {
            val rect = place(centre, side, if (side == CircleChipSide.ABOVE) row else column)
            val nearestX = centre.x.coerceIn(rect.left, rect.right)
            val nearestY = centre.y.coerceIn(rect.top, rect.bottom)
            val distance = (Offset(nearestX, nearestY) - centre).getDistance()
            (distance >= 100f) shouldBe true
        }
    }
})
