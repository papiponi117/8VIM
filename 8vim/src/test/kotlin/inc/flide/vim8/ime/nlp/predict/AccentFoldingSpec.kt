package inc.flide.vim8.ime.nlp.predict

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe

class AccentFoldingSpec : FunSpec({
    test("fold removes accents and keeps plain text as it is") {
        TextContext.fold("días") shouldBe "dias"
        TextContext.fold("año") shouldBe "ano"
        TextContext.fold("über") shouldBe "uber"
        TextContext.fold("canción") shouldBe "cancion"
        TextContext.fold("hello") shouldBe "hello"
    }

    val spanish = starterPack(
        words = mapOf(
            "día" to 300L, "días" to 200L, "diario" to 50L, "dinero" to 80L,
            "año" to 400L, "anoche" to 30L, "buenos" to 500L, "sí" to 900L, "si" to 800L
        ),
        pairs = mapOf("buenos" to mapOf("días" to 150L)),
        language = "es"
    )

    test("a pack finds accented words from a plain prefix") {
        val found = spanish.wordsStartingWith("dia").map(spanish::form)
        found shouldContainAll listOf("día", "días", "diario")
        ("dinero" in found) shouldBe false
    }

    test("an accented prefix still matches") {
        spanish.wordsStartingWith("dí").map(spanish::form) shouldContainAll
            listOf("día", "días", "diario")
    }

    test("words keep their accents in suggestions") {
        val predictor = NextWordPredictor(PersonalModel(), listOf(spanish))
        predictor.suggest(WordContext(previous = null, prefix = "ano")) shouldContain "año"
        predictor.suggest(WordContext(previous = "buenos", prefix = "dia")).first() shouldBe
            "días"
    }

    test("learned words are found without their accents") {
        val personal = PersonalModel()
        personal.learn(CommittedWord(previous = null, word = "canción"))
        personal.wordsStartingWith("cancio").keys shouldBe setOf("canción")
    }
})
