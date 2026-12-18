package inc.flide.vim8.ime.nlp.predict

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.random.Random

fun starterPack(
    words: Map<String, Long>,
    pairs: Map<String, Map<String, Long>>,
    language: String = "en"
): StarterPack {
    val bytes = ByteArrayOutputStream()
    StarterPack.write(bytes, language, words, pairs)
    return StarterPack.read(ByteArrayInputStream(bytes.toByteArray()))
}

class NextWordPredictorSpec : FunSpec({
    val english = starterPack(
        words = mapOf(
            "I" to 900, "want" to 120, "to" to 2000, "the" to 4000, "go" to 300,
            "be" to 800, "eat" to 60, "you" to 700, "think" to 90, "English" to 30,
            "a" to 3000
        ).mapValues { it.value.toLong() },
        pairs = mapOf(
            "want" to mapOf("to" to 100L, "the" to 8L, "a" to 4L),
            "to" to mapOf("be" to 60L, "go" to 30L, "eat" to 8L, "the" to 40L),
            "i" to mapOf("want" to 50L, "think" to 40L),
            SENTENCE_START to mapOf("I" to 200L, "the" to 50L, "you" to 20L)
        )
    )
    lateinit var personal: PersonalModel
    lateinit var predictor: NextWordPredictor

    beforeTest {
        personal = PersonalModel()
        predictor = NextWordPredictor(personal, listOf(english))
    }

    fun suggest(text: String) = predictor.suggest(TextContext.parse(text))

    fun type(text: String) {
        // Learn every word as if its following space had just been typed.
        for (end in text.indices) {
            if (text[end] != ' ') continue
            TextContext.committedWord(text.substring(0, end + 1))?.let(predictor::learn)
        }
    }

    context("ranking") {
        test("the top 3 followers of the previous word, best first") {
            suggest("I want ") shouldContainExactly listOf("to", "the", "a")
        }

        test("followers are filtered by what is typed") {
            suggest("I want to b") shouldContainExactly listOf("be")
        }

        test("too few followers: filled with common words that match") {
            suggest("I want to e") shouldContainExactly listOf("eat", "English")
        }

        test("never more than 3") {
            suggest("to ") shouldHaveSize 3
        }

        test("the word already typed is not suggested again") {
            suggest("I want to") shouldNotContain "to"
        }

        test("no context (after a comma): the most common words") {
            suggest("Well, ") shouldContainExactly listOf("a", "the", "to")
        }

        test("numbers get no suggestions") {
            suggest("room 12") shouldBe emptyList()
        }
    }

    context("personal counts weigh 3 times") {
        test("a few personal uses beat a starter favourite") {
            // starter: want -> to scores 8 (100 -> log2 ~ 7.6 + 1); 3 uses x 3 = 9
            repeat(3) { type("I want pizza ") }
            suggest("I want ").first() shouldBe "pizza"
        }

        test("one personal use does not") {
            type("I want pizza ")
            suggest("I want ").first() shouldBe "to"
        }

        test("personal words fill in when the starter pack does not know them") {
            type("call Mireia ")
            suggest("call ") shouldContainExactly listOf("Mireia", "a", "the")
        }
    }

    context("capitalisation") {
        test("suggested in the user's usual form") {
            repeat(2) { type("I love iPhone ") }
            suggest("I love ").first() shouldBe "iPhone"
        }

        test("capitalised like the typed start, else the starter form") {
            suggest("I want to learn E") shouldContainExactly listOf("Eat", "English")
            suggest("I want to learn e") shouldContainExactly listOf("eat", "English")
        }

        test("capitalised at the start of a sentence") {
            suggest("Done. ") shouldContainExactly listOf("I", "The", "You")
        }

        test("all caps when typing in caps") {
            suggest("I WANT TO TH") shouldContainExactly listOf("THE", "THINK")
        }
    }

    context("lookup speed") {
        test("a lookup takes under 5 ms with a large pack and personal table") {
            val random = Random(42)
            val vocabulary = generateSequence {
                String(CharArray(4 + random.nextInt(6)) { 'a' + random.nextInt(26) })
            }.distinct().take(40_000).toList()
            val words = vocabulary.associateWith { (1 + random.nextInt(5000)).toLong() }
            val pairs = vocabulary.take(20_000).associateWith { _ ->
                List(32) { vocabulary[random.nextInt(vocabulary.size)] }
                    .distinct()
                    .associateWith { (1 + random.nextInt(200)).toLong() }
            }
            val big = starterPack(words, pairs)
            val bigPersonal = PersonalModel()
            repeat(20_000) {
                bigPersonal.learn(
                    CommittedWord(
                        TextContext.key(vocabulary[random.nextInt(2000)]),
                        vocabulary[random.nextInt(5000)]
                    )
                )
            }
            val fast = NextWordPredictor(bigPersonal, listOf(big, english))
            val contexts = List(500) {
                val previous = TextContext.key(vocabulary[random.nextInt(2000)])
                val prefix = vocabulary[random.nextInt(vocabulary.size)].take(random.nextInt(3))
                WordContext(previous, prefix)
            }
            repeat(200) { fast.suggest(contexts[it]) } // warm up the JIT
            val times = contexts.map {
                val start = System.nanoTime()
                fast.suggest(it)
                System.nanoTime() - start
            }.sorted()
            val medianMs = times[times.size / 2] / 1_000_000.0
            val p95Ms = times[times.size * 95 / 100] / 1_000_000.0
            println("lookup median ${"%.3f".format(medianMs)} ms, p95 ${"%.3f".format(p95Ms)} ms")
            (p95Ms * 1000).toInt() shouldBeLessThan 5_000
        }
    }
})
