package inc.flide.vim8.ime.ui.floating

import androidx.compose.ui.geometry.Size
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe

class SizeExtensionSpec : FunSpec({
    val screenSize = Size(10f, 10f)

    context("min/max width/height") {
        test("min") {
            screenSize.minWidth shouldBe 6f
            screenSize.minHeight shouldBe 6f
        }

        test("max") {
            screenSize.maxWidth shouldBe 8f
            screenSize.maxHeight shouldBe 8f
        }
    }

    test("coerceIn") {
        Size.Zero.coerceIn(screenSize) shouldBe Size(6f, 6f)
    }

    context("large unfolded foldable screen (dp)") {
        val unfolded = Size(830f, 900f)

        test("the floating keyboard can be made as small as on a phone") {
            unfolded.minWidth shouldBe FLOATING_MIN_SIDE_DP
            unfolded.minHeight shouldBe FLOATING_MIN_SIDE_DP
            Size.Zero.coerceIn(unfolded) shouldBe Size(180f, 180f)
        }

        test("it can still grow to 80% of the short side") {
            unfolded.maxWidth shouldBe 664f
        }

        test("the default size is capped") {
            unfolded.defaultSide shouldBe FLOATING_DEFAULT_SIDE_DP
        }
    }

    test("a folded phone screen keeps its old default size") {
        val folded = Size(390f, 860f)
        folded.minWidth shouldBe FLOATING_MIN_SIDE_DP
        folded.defaultSide shouldBe (234f plusOrMinus 0.01f)
    }
})
