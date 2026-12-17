package inc.flide.vim8.ime.nlp.predict

import android.text.InputType
import android.view.inputmethod.EditorInfo
import inc.flide.vim8.ime.nlp.predict.SuggestionPolicy.Companion.withUserSettings
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

class SuggestionPolicySpec : FunSpec({
    val text = InputType.TYPE_CLASS_TEXT
    val allowed = SuggestionPolicy(canSuggest = true, canLearn = true)

    test("a plain text field allows suggestions and learning") {
        SuggestionPolicy.of(text, 0) shouldBe allowed
    }

    test("a message field with auto-correct and capitalisation flags is allowed") {
        val type = text or InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE or
            InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        SuggestionPolicy.of(type, EditorInfo.IME_ACTION_SEND) shouldBe allowed
    }

    context("password fields block suggesting and learning") {
        withData(
            nameFn = { it.first },
            "text password" to (text or InputType.TYPE_TEXT_VARIATION_PASSWORD),
            "visible password" to (text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD),
            "web password" to (text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD),
            "number password" to
                (InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        ) { (_, type) ->
            SuggestionPolicy.of(type, 0) shouldBe SuggestionPolicy.BLOCKED
        }
    }

    context("web address and email fields get no suggestions") {
        withData(
            nameFn = { it.first },
            "web address" to (text or InputType.TYPE_TEXT_VARIATION_URI),
            "email" to (text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
            "web email" to (text or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)
        ) { (_, type) ->
            SuggestionPolicy.of(type, 0) shouldBe SuggestionPolicy.BLOCKED
        }
    }

    test("a field flagged no-suggestions blocks both") {
        SuggestionPolicy.of(text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 0) shouldBe
            SuggestionPolicy.BLOCKED
    }

    test("a field flagged no-personalised-learning (incognito) blocks both") {
        SuggestionPolicy.of(text, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) shouldBe
            SuggestionPolicy.BLOCKED
    }

    context("non-text fields are blocked") {
        withData(
            nameFn = { it.first },
            "number" to InputType.TYPE_CLASS_NUMBER,
            "phone" to InputType.TYPE_CLASS_PHONE,
            "date" to InputType.TYPE_CLASS_DATETIME,
            "unknown (null type)" to InputType.TYPE_NULL
        ) { (_, type) ->
            SuggestionPolicy.of(type, 0) shouldBe SuggestionPolicy.BLOCKED
        }
    }

    test("no field at all is blocked") {
        SuggestionPolicy.of(null) shouldBe SuggestionPolicy.BLOCKED
    }

    context("the user's switches") {
        test("suggestions off turns off learning too") {
            allowed.withUserSettings(suggestionsOn = false, learningOn = true) shouldBe
                SuggestionPolicy.BLOCKED
        }

        test("learning off keeps suggestions") {
            allowed.withUserSettings(suggestionsOn = true, learningOn = false) shouldBe
                SuggestionPolicy(canSuggest = true, canLearn = false)
        }

        test("the switches never unblock a password field") {
            val blocked = SuggestionPolicy.BLOCKED
            blocked.withUserSettings(suggestionsOn = true, learningOn = true) shouldBe blocked
        }
    }
})
