package inc.flide.vim8.ime.nlp.predict

import android.text.InputType
import android.view.inputmethod.EditorInfo

/**
 * What the keyboard may do with the text of the current field.
 *
 * Suggestions and learning are both refused in:
 * - password fields (text password, visible password, web password, number password);
 * - fields that ask for no suggestions ([InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS]);
 * - fields that ask for no personalised learning
 *   ([EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING]); browsers set this in incognito tabs,
 *   which is the only incognito signal Android gives a keyboard (8VIM has no incognito
 *   mode of its own);
 * - web address and email address fields, where suggestions get in the way;
 * - anything that is not a text field (numbers, phone numbers, dates, unknown).
 *
 * The user's own switches (suggestions off, learning off) are applied on top of this.
 */
data class SuggestionPolicy(val canSuggest: Boolean, val canLearn: Boolean) {
    companion object {
        val BLOCKED = SuggestionPolicy(canSuggest = false, canLearn = false)
        private val ALLOWED = SuggestionPolicy(canSuggest = true, canLearn = true)

        private val PASSWORD_VARIATIONS = setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )

        /** Web addresses and email addresses: word suggestions only get in the way there. */
        private val ADDRESS_VARIATIONS = setOf(
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
        )

        fun of(editorInfo: EditorInfo?): SuggestionPolicy =
            if (editorInfo == null) BLOCKED else of(editorInfo.inputType, editorInfo.imeOptions)

        fun of(inputType: Int, imeOptions: Int): SuggestionPolicy {
            if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) {
                return BLOCKED
            }
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            if (variation in PASSWORD_VARIATIONS || variation in ADDRESS_VARIATIONS) {
                return BLOCKED
            }
            if (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0) return BLOCKED
            if (imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0) {
                return BLOCKED
            }
            return ALLOWED
        }

        /** Applies the user's switches on top of what the field allows. */
        fun SuggestionPolicy.withUserSettings(
            suggestionsOn: Boolean,
            learningOn: Boolean
        ): SuggestionPolicy = SuggestionPolicy(
            canSuggest = canSuggest && suggestionsOn,
            canLearn = canLearn && suggestionsOn && learningOn
        )
    }
}
