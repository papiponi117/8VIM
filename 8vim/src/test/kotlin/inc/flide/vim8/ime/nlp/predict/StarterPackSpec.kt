package inc.flide.vim8.ime.nlp.predict

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.io.ByteArrayInputStream
import java.io.IOException

class StarterPackSpec : FunSpec({
    context("quantize") {
        withData(
            nameFn = { "${it.first} -> ${it.second}" },
            0L to 0,
            1L to 1,
            2L to 2,
            100L to 8,
            1_000_000L to 15
        ) { (count, expected) ->
            StarterPack.quantize(count) shouldBe expected
        }
    }

    val pack = starterPack(
        words = mapOf("The" to 50L, "cat" to 10L, "car" to 4L, "Madrid" to 3L),
        pairs = mapOf(
            "the" to mapOf("cat" to 6L, "car" to 2L),
            SENTENCE_START to mapOf("The" to 9L)
        ),
        language = "es"
    )

    test("round trip keeps language, forms and order") {
        pack.language shouldBe "es"
        pack.wordCount shouldBe 4
        pack.form(pack.indexOf("madrid")) shouldBe "Madrid"
        pack.wordScore(pack.indexOf("the")) shouldBe StarterPack.quantize(50)
    }

    test("followers come best first, sentence start included") {
        pack.followers("the").map { pack.key(it.first) } shouldContainExactly listOf("cat", "car")
        pack.followers(SENTENCE_START).map { pack.key(it.first) } shouldContainExactly listOf("the")
        pack.followers("dog") shouldBe emptyList()
    }

    test("prefix search") {
        pack.wordsStartingWith("ca").map(pack::key) shouldContainExactly listOf("car", "cat")
        pack.wordsStartingWith("x").size shouldBe 0
    }

    test("a file that is not a pack is refused") {
        shouldThrow<IOException> {
            StarterPack.read(ByteArrayInputStream("hello world".toByteArray()))
        }
    }
})
