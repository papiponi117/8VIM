package inc.flide.vim8.ime.nlp

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import inc.flide.vim8.ime.nlp.predict.MemoryStore
import inc.flide.vim8.ime.nlp.predict.PersonalModel
import inc.flide.vim8.ime.nlp.predict.starterPack
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

private fun field(inputType: Int, imeOptions: Int = 0) = EditorInfo().also {
    it.inputType = inputType
    it.imeOptions = imeOptions
}

private val plainText = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_NORMAL
private val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

class SuggestionsManagerSpec : FunSpec({
    lateinit var store: MemoryStore
    lateinit var personal: PersonalModel
    lateinit var ic: InputConnection
    var textBefore = ""

    fun manager(): SuggestionsManager = SuggestionsManager(
        personal = personal,
        loadPack = { language ->
            starterPack(
                words = mapOf("good" to 50L, "morning" to 40L, "night" to 30L),
                pairs = mapOf("good" to mapOf("morning" to 20L, "night" to 10L)),
                language = language
            )
        },
        dispatcher = Dispatchers.Unconfined,
        inputConnection = { ic }
    ).also { it.configure(suggestionsOn = true, learningOn = true, languages = setOf("en")) }

    beforeTest {
        store = MemoryStore()
        personal = PersonalModel(store)
        textBefore = ""
        ic = mockk(relaxed = true) {
            every { getTextBeforeCursor(any(), any()) } answers { textBefore }
        }
    }

    test("suggests in a plain text field") {
        val manager = manager()
        manager.onStartInput(field(plainText))
        manager.onTextBeforeCursor("good ")
        manager.suggestions.value.take(2) shouldBe listOf("morning", "night")
    }

    test("learns a finished word pair in a plain text field") {
        val manager = manager()
        manager.onStartInput(field(plainText))
        manager.onWordBoundaryTyped("see you ")
        personal.pairCount("see", "you") shouldBe 1f
    }

    test("a password field gets no suggestions and learns nothing") {
        val manager = manager()
        manager.onStartInput(field(password))
        manager.onTextBeforeCursor("good ")
        manager.suggestions.value.shouldBeEmpty()

        textBefore = "hunter two "
        manager.onWordBoundaryTyped()
        manager.onWordBoundaryTyped("hunter two ")
        manager.commitWord("secret")

        personal.size shouldBe 0
        store.words.keys.shouldBeEmpty()
        store.pairs.keys.shouldBeEmpty()
        verify(exactly = 0) { ic.commitText(any(), any()) }
    }

    test("a field flagged no personalised learning (incognito) neither suggests nor learns") {
        val manager = manager()
        manager.onStartInput(field(plainText, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING))
        manager.onTextBeforeCursor("good ")
        manager.suggestions.value.shouldBeEmpty()

        textBefore = "good morning "
        manager.commitWord("morning")
        personal.size shouldBe 0
    }

    test("learning switched off keeps suggestions but stores nothing") {
        val manager = manager()
        manager.configure(suggestionsOn = true, learningOn = false, languages = setOf("en"))
        manager.onStartInput(field(plainText))
        manager.onWordBoundaryTyped("see you ")
        personal.size shouldBe 0
    }

    test("suggestions switched off show nothing and learn nothing") {
        val manager = manager()
        manager.configure(suggestionsOn = false, learningOn = true, languages = setOf("en"))
        manager.onStartInput(field(plainText))
        manager.onTextBeforeCursor("good ")
        manager.onWordBoundaryTyped("see you ")
        manager.suggestions.value.shouldBeEmpty()
        personal.size shouldBe 0
    }

    test("tapping a suggestion replaces the partial word and learns it") {
        val manager = manager()
        manager.onStartInput(field(plainText))
        textBefore = "good mo"
        manager.onTextBeforeCursor("good mo")
        every { ic.getTextBeforeCursor(any(), any()) } returnsMany
            listOf("good mo", "good morning ")
        manager.commitWord("morning")

        verify { ic.deleteSurroundingText(2, 0) }
        verify { ic.commitText("morning ", 1) }
        personal.pairCount("good", "morning") shouldBe 1f
        manager.suggestions.value.shouldBeEmpty()
    }

    test("a tap after the text changed does nothing") {
        val manager = manager()
        manager.onStartInput(field(plainText))
        manager.onTextBeforeCursor("good mo")
        textBefore = "good mor"
        manager.commitWord("morning")

        verify(exactly = 0) { ic.deleteSurroundingText(any(), any()) }
        verify(exactly = 0) { ic.commitText(any(), any()) }
        manager.suggestions.value.shouldBeEmpty()
    }

    test("a tap while text is selected does nothing") {
        val manager = manager()
        manager.onStartInput(field(plainText))
        textBefore = "good mo"
        manager.onTextBeforeCursor("good mo")
        every { ic.getSelectedText(any()) } returns "mo"
        manager.commitWord("morning")

        verify(exactly = 0) { ic.commitText(any(), any()) }
    }

    test("clear learned data deletes every learned word from memory and the store") {
        val manager = manager()
        manager.onStartInput(field(plainText))
        manager.onWordBoundaryTyped("see you ")
        manager.onWordBoundaryTyped("you soon ")
        personal.pairCount("you", "soon") shouldBe 1f

        runBlocking { manager.clearLearnedData().join() }

        personal.size shouldBe 0
        store.cleared shouldBe 1
        store.words.keys.shouldBeEmpty()
        manager.suggestions.value.shouldBeEmpty()
    }
})
