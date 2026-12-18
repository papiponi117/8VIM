package inc.flide.vim8.ime.nlp.predict

import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class TextContextSpec : FunSpec({
    context("parse") {
        withData(
            nameFn = { "'${it.first}'" },
            "" to WordContext(SENTENCE_START, ""),
            "Hel" to WordContext(SENTENCE_START, "Hel"),
            "I want " to WordContext("want", ""),
            "I want to" to WordContext("want", "to"),
            "I WANT " to WordContext("want", ""),
            "Done. " to WordContext(SENTENCE_START, ""),
            "Done. Th" to WordContext(SENTENCE_START, "Th"),
            "Line\n" to WordContext(SENTENCE_START, ""),
            "Hello, " to WordContext(null, ""),
            "call 555 " to WordContext(null, ""),
            "it's " to WordContext("it's", ""),
            "it’s go" to WordContext("it's", "go"),
            "¿Qué " to WordContext("qué", ""),
            "¿Qu" to WordContext(SENTENCE_START, "Qu")
        ) { (text, expected) ->
            TextContext.parse(text) shouldBe expected
        }
    }

    context("committedWord") {
        withData(
            nameFn = { "'${it.first}'" },
            "Hello " to CommittedWord(SENTENCE_START, "Hello"),
            "I want " to CommittedWord("i", "want"),
            "I want to." to CommittedWord("want", "to"),
            "so, then " to CommittedWord(null, "then"),
            "it’s " to CommittedWord(SENTENCE_START, "it’s")
        ) { (text, expected) ->
            TextContext.committedWord(text) shouldBe expected
        }

        withData(
            nameFn = { "nothing to learn in '$it'" },
            "",
            "hello",
            "  ",
            "room 101 ",
            "abc123 ",
            "${"a".repeat(MAX_WORD_LENGTH + 1)} "
        ) { text ->
            TextContext.committedWord(text).shouldBeNull()
        }
    }
})
