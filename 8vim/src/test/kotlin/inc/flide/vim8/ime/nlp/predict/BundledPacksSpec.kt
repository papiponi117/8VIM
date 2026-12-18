package inc.flide.vim8.ime.nlp.predict

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import java.io.File

/** The packs shipped in the app, as written by scripts/build_starter_pack.py. */
class BundledPacksSpec : FunSpec({
    fun pack(language: String): Pair<File, StarterPack> {
        val file = File("src/main/assets/predict/$language.pack")
        return file to file.inputStream().use(StarterPack::read)
    }

    fun suggest(pack: StarterPack, text: String) =
        NextWordPredictor(PersonalModel(), listOf(pack)).suggest(TextContext.parse(text))

    test("English loads, is under 2 MB and suggests sensible next words") {
        val (file, english) = pack("en")
        file.length() shouldBeLessThan 2L * 1024 * 1024
        english.language shouldBe "en"
        english.wordCount shouldBeGreaterThan 5_000
        suggest(english, "I want ") shouldContain "to"
        suggest(english, "Thank ") shouldContain "you"
        suggest(english, "Done. ").first().first().isUpperCase() shouldBe true
    }

    test("the frequency list fills in words the treebank lacks") {
        val (_, english) = pack("en")
        english.wordCount shouldBeGreaterThan 40_000
        suggest(english, "I am so beautif") shouldContain "beautiful"
        suggest(english, "the refrig") shouldContain "refrigerator"
    }

    test("Spanish loads, is under 2 MB and suggests sensible next words") {
        val (file, spanish) = pack("es")
        file.length() shouldBeLessThan 2L * 1024 * 1024
        spanish.language shouldBe "es"
        spanish.wordCount shouldBeGreaterThan 5_000
        suggest(spanish, "Vamos a ") shouldContain "la"
        suggest(spanish, "por ") shouldContain "el"
    }

    test("Spanish words are found when typed without accents") {
        val (_, spanish) = pack("es")
        suggest(spanish, "Buenos dia") shouldContain "días"
        suggest(spanish, "Feliz cumplea") shouldContain "cumpleaños"
    }
})
