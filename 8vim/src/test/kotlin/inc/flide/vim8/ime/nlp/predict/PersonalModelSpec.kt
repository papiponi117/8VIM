package inc.flide.vim8.ime.nlp.predict

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class PersonalModelSpec : FunSpec({
    var day = 100L
    lateinit var store: MemoryStore
    lateinit var model: PersonalModel

    beforeTest {
        day = 100L
        store = MemoryStore()
        model = PersonalModel(store) { day }
    }

    fun learn(previous: String?, word: String) = model.learn(CommittedWord(previous, word))

    context("counting") {
        test("a word and the pair before it are counted in lowercase") {
            learn("i", "Want")
            learn("i", "want")
            model.wordCount("want") shouldBe 2f
            model.pairCount("i", "want") shouldBe 2f
        }

        test("no previous word: only the word is counted") {
            learn(null, "then")
            model.wordCount("then") shouldBe 1f
            model.followers("then").shouldBeEmpty()
        }

        test("only words and pairs reach the store") {
            learn("i", "want")
            store.words.keys shouldBe setOf("want")
            store.pairs shouldBe mapOf(("i" to "want") to 1f)
        }

        test("numbers and long runs are not learned") {
            learn("i", "1234")
            learn("i", "a".repeat(MAX_WORD_LENGTH + 1))
            model.size shouldBe 0
        }
    }

    context("capitalisation") {
        test("the usual form wins") {
            learn("in", "Madrid")
            learn("to", "Madrid")
            learn("to", "madrid")
            model.usualForm("madrid") shouldBe "Madrid"
        }

        test("a capital at the start of a sentence does not count as a form") {
            learn(SENTENCE_START, "Hello")
            model.usualForm("hello").shouldBeNull()
            learn("say", "hello")
            model.usualForm("hello") shouldBe "hello"
        }
    }

    context("decay") {
        test("counts fade slowly, day by day") {
            learn("i", "want")
            day += 30
            model.decayIfDue() shouldBe true
            model.wordCount("want") shouldBe (0.635f plusOrMinus 0.01f)
            model.pairCount("i", "want") shouldBe (0.635f plusOrMinus 0.01f)
        }

        test("decay keeps counting across restarts") {
            learn("i", "want")
            PersonalModel(store) { day }.load() // first start: the day is remembered
            day += 30
            val restarted = PersonalModel(store) { day }
            restarted.load()
            restarted.wordCount("want") shouldBe (0.635f plusOrMinus 0.01f)
        }

        test("nothing happens twice on the same day") {
            learn("i", "want")
            day += 1
            model.decayIfDue() shouldBe true
            model.decayIfDue() shouldBe false
        }

        test("a count that fades below the minimum is dropped, in the store too") {
            learn("i", "want")
            day += 200
            model.decayIfDue()
            model.size shouldBe 0
            store.words.isEmpty() shouldBe true
            store.pairs.isEmpty() shouldBe true
        }

        test("a word used often outlives one used once") {
            repeat(10) { learn("i", "want") }
            learn("i", "wander")
            day += 80
            model.decayIfDue()
            model.wordCount("wander") shouldBe 0f
            (model.wordCount("want") > 2f) shouldBe true
        }
    }

    context("clear learned data") {
        test("empties memory and the store") {
            learn("i", "want")
            learn("want", "to")
            model.clear()
            model.size shouldBe 0
            model.followers("i").shouldBeEmpty()
            store.cleared shouldBe 1
            store.load() shouldBe PersonalData()
        }

        test("loading after a clear brings nothing back") {
            learn("i", "want")
            model.clear()
            val fresh = PersonalModel(store) { day }
            fresh.load()
            fresh.size shouldBe 0
        }
    }

    test("load restores what was saved") {
        learn("i", "want")
        learn("in", "Madrid")
        val fresh = PersonalModel(store) { day }
        fresh.load()
        fresh.pairCount("i", "want") shouldBe 1f
        fresh.usualForm("madrid") shouldBe "Madrid"
    }
})

/** A [PersonalStore] in memory, recording what was written. */
class MemoryStore : PersonalStore {
    val words = HashMap<String, StoredWord>()
    val pairs = HashMap<Pair<String, String>, Float>()
    var lastDecayDay: Long? = null
    var cleared = 0

    override fun load() = PersonalData(
        words = words.toMap(),
        pairs = pairs.entries.groupBy({ it.key.first }, { it.key.second to it.value })
            .mapValues { it.value.toMap() },
        lastDecayDay = lastDecayDay
    )

    override fun saveWord(key: String, count: Float, forms: Map<String, Float>) {
        words[key] = StoredWord(count, forms.toMap())
    }

    override fun savePair(previous: String, key: String, count: Float) {
        pairs[previous to key] = count
    }

    override fun replaceAll(data: PersonalData) {
        words.clear()
        pairs.clear()
        words.putAll(data.words)
        data.pairs.forEach { (previous, next) ->
            next.forEach { (key, count) -> pairs[previous to key] = count }
        }
        lastDecayDay = data.lastDecayDay
    }

    override fun clear() {
        words.clear()
        pairs.clear()
        lastDecayDay = null
        cleared++
    }
}
