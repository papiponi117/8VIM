package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class CirclePlanSpec : FunSpec({
    // A 1080 x 2400 phone with a 100 px status bar and a 60 px gesture bar.
    val window = Size(1080f, 2400f)
    val safe = Rect(30f, 100f, 1050f, 2340f)
    val base = CirclePlanInput(
        window = window,
        safe = safe,
        radius = 200f,
        margin = 20f,
        placement = CirclePlacement.DOCKED,
        handedness = CircleHandedness.CENTER,
        freeFraction = null
    )

    test("docked, centred under the input box") {
        CirclePlan.centre(base) shouldBe Offset(540f, 2120f)
    }

    test("docked, right handed sits bottom-right with the margin") {
        CirclePlan.centre(base.copy(handedness = CircleHandedness.RIGHT)) shouldBe
            Offset(830f, 2120f)
    }

    test("docked, left handed sits bottom-left with the margin") {
        CirclePlan.centre(base.copy(handedness = CircleHandedness.LEFT)) shouldBe
            Offset(250f, 2120f)
    }

    test("docked: the app gives up only the strip that holds the circle") {
        val centre = CirclePlan.centre(base)
        CirclePlan.contentTop(base, centre) shouldBe 1900f
    }

    test("free, low on the screen: the text field moves above the circle") {
        val free = base.copy(placement = CirclePlacement.FREE, freeFraction = Offset(0.3f, 0.8f))
        // centre y 1920, radius 200, margin 20
        CirclePlan.contentTop(free, CirclePlan.centre(free)) shouldBe 1700f
    }

    test("free, high on the screen: the circle overlays and the app keeps the screen") {
        val free = base.copy(placement = CirclePlacement.FREE, freeFraction = Offset(0.5f, 0.3f))
        CirclePlan.contentTop(free, CirclePlan.centre(free)) shouldBe 2400f
    }

    test("free with keep-field-above off: the app is not resized") {
        val free = base.copy(
            placement = CirclePlacement.FREE,
            freeFraction = Offset(0.3f, 0.8f),
            keepFieldAbove = false
        )
        CirclePlan.contentTop(free, CirclePlan.centre(free)) shouldBe 2400f
    }

    test("docked ignores keep-field-above") {
        val docked = base.copy(keepFieldAbove = false)
        CirclePlan.contentTop(docked, CirclePlan.centre(docked)) shouldBe 1900f
    }

    test("free: saved fraction is used") {
        val free = base.copy(placement = CirclePlacement.FREE, freeFraction = Offset(0.5f, 0.3f))
        CirclePlan.centre(free) shouldBe Offset(540f, 720f)
    }

    test("free: a position off screen is pulled back inside the safe area") {
        val free = base.copy(placement = CirclePlacement.FREE, freeFraction = Offset(1f, 1f))
        CirclePlan.centre(free) shouldBe Offset(830f, 2120f)
    }

    test("free with no saved position starts at the docked spot") {
        CirclePlan.centre(base.copy(placement = CirclePlacement.FREE)) shouldBe
            Offset(540f, 2120f)
    }

    test("a centred circle on an unfolded foldable is moved off the hinge") {
        val unfolded = base.copy(
            window = Size(2100f, 2200f),
            safe = Rect(0f, 100f, 2100f, 2150f),
            hinges = listOf(Rect(1045f, 0f, 1055f, 2200f))
        )
        val centre = CirclePlan.centre(unfolded)
        (centre.x + 220f <= 1045f || centre.x - 220f >= 1055f) shouldBe true
    }

    test("posture keys separate phone, unfolded and landscape") {
        CirclePlan.postureKey(393f, 873f) shouldBe "compact-portrait"
        CirclePlan.postureKey(700f, 760f) shouldBe "medium-portrait"
        CirclePlan.postureKey(873f, 393f) shouldBe "expanded-landscape"
    }
})
