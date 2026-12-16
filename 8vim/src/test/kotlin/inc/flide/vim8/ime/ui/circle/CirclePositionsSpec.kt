package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe

class CirclePositionsSpec : FunSpec({
    test("round trip keeps one position per posture") {
        val raw = CirclePositions.serialize(
            mapOf(
                "compact-portrait" to Offset(0.8f, 0.7f),
                "expanded-landscape" to Offset(0.25f, 0.5f)
            )
        )
        CirclePositions.parse(raw) shouldBe mapOf(
            "compact-portrait" to Offset(0.8f, 0.7f),
            "expanded-landscape" to Offset(0.25f, 0.5f)
        )
    }

    test("with replaces only the given posture, without removes it") {
        val raw = CirclePositions.with("a=0.1,0.2;b=0.3,0.4", "a", Offset(0.9f, 0.9f))
        CirclePositions.parse(raw) shouldBe mapOf(
            "a" to Offset(0.9f, 0.9f),
            "b" to Offset(0.3f, 0.4f)
        )
        CirclePositions.parse(CirclePositions.without(raw, "a")) shouldBe
            mapOf("b" to Offset(0.3f, 0.4f))
    }

    test("garbage is ignored and values are kept on screen") {
        CirclePositions.parse("").shouldBeEmpty()
        CirclePositions.parse("x;=1,2;a=1;b=NaN,1;c=foo,1").shouldBeEmpty()
        CirclePositions.parse("a=-3,7") shouldBe mapOf("a" to Offset(0f, 1f))
    }
})
