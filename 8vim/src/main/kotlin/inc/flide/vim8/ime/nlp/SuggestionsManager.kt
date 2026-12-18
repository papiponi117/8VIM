package inc.flide.vim8.ime.nlp

import android.content.Context
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import inc.flide.vim8.AppPrefs
import inc.flide.vim8.Vim8ImeService
import inc.flide.vim8.ime.nlp.predict.NextWordPredictor
import inc.flide.vim8.ime.nlp.predict.PersonalModel
import inc.flide.vim8.ime.nlp.predict.SqlitePersonalStore
import inc.flide.vim8.ime.nlp.predict.StarterPack
import inc.flide.vim8.ime.nlp.predict.SuggestionPolicy
import inc.flide.vim8.ime.nlp.predict.SuggestionPolicy.Companion.withUserSettings
import inc.flide.vim8.ime.nlp.predict.TextContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Offline next-word suggestions for the keyboard.
 *
 * Everything happens on the device: starter packs come from the app's own assets, learned
 * counts live in a private database ([SqlitePersonalStore]), and the app has no network
 * permission. What may be suggested or learned in the current field is decided by
 * [SuggestionPolicy] (no passwords, no fields that ask for no suggestions or no
 * personalised learning) and the user's switches.
 *
 * Work runs in order on one background thread; [suggestions] holds the latest result.
 */
class SuggestionsManager internal constructor(
    private val personal: PersonalModel,
    private val loadPack: (language: String) -> StarterPack?,
    dispatcher: CoroutineDispatcher,
    private val inputConnection: () -> InputConnection?
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    constructor(context: Context) : this(
        personal = PersonalModel(SqlitePersonalStore(context.applicationContext)),
        loadPack = assetPackLoader(context.applicationContext),
        dispatcher = Dispatchers.IO.limitedParallelism(1),
        inputConnection = { Vim8ImeService.currentInputConnection() }
    )

    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private val predictor = NextWordPredictor(personal)
    private val packs = HashMap<String, StarterPack>()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    @Volatile
    private var fieldPolicy = SuggestionPolicy.BLOCKED

    @Volatile
    private var suggestionsOn = false

    @Volatile
    private var learningOn = true

    /** What is allowed right now, in this field with the user's settings. */
    val policy: SuggestionPolicy
        get() = fieldPolicy.withUserSettings(suggestionsOn, learningOn)

    /** Text before the cursor that the current suggestions were made for. */
    @Volatile
    private var shownFor: String? = null

    /** Length of the partial word before the cursor, replaced when a suggestion is chosen. */
    @Volatile
    var currentWordLength: Int = 0
        private set

    init {
        scope.launch { personal.load() }
    }

    /** Follows the user's settings in [prefs]. */
    fun bind(prefs: AppPrefs) {
        val prediction = prefs.wordPrediction
        fun update() = configure(
            suggestionsOn = prediction.enabled.get(),
            learningOn = prediction.learningEnabled.get(),
            languages = buildSet {
                if (prediction.packEnglish.get()) add("en")
                if (prediction.packSpanish.get()) add("es")
            }
        )
        update()
        prediction.enabled.observe { update() }
        prediction.learningEnabled.observe { update() }
        prediction.packEnglish.observe { update() }
        prediction.packSpanish.observe { update() }
    }

    fun configure(suggestionsOn: Boolean, learningOn: Boolean, languages: Set<String>) {
        this.suggestionsOn = suggestionsOn
        this.learningOn = learningOn
        if (!suggestionsOn) clearSuggestions()
        scope.launch {
            packs.keys.retainAll(languages)
            for (language in languages) {
                if (language !in packs) loadPack(language)?.let { packs[language] = it }
            }
            predictor.packs = packs.values.toList()
        }
    }

    /** A new field gets focus: decide what is allowed in it. */
    fun onStartInput(editorInfo: EditorInfo?) {
        fieldPolicy = SuggestionPolicy.of(editorInfo)
        clearSuggestions()
    }

    /** The text before the cursor changed: update the suggestions. */
    fun onTextBeforeCursor(text: CharSequence) {
        if (!policy.canSuggest) {
            clearSuggestions()
            return
        }
        val context = TextContext.parse(text)
        currentWordLength = context.prefix.length
        shownFor = text.toString()
        scope.launch {
            _suggestions.value = if (policy.canSuggest) predictor.suggest(context) else emptyList()
        }
    }

    /**
     * The keyboard just typed a space or punctuation: learn the word it finished, and the
     * word before it. Nothing is learned when the field or the settings do not allow it.
     */
    fun onWordBoundaryTyped(textBeforeCursor: CharSequence?) {
        if (textBeforeCursor == null || !policy.canLearn) return
        val committed = TextContext.committedWord(textBeforeCursor) ?: return
        scope.launch { if (policy.canLearn) predictor.learn(committed) }
    }

    /** Reads the text before the cursor and calls [onWordBoundaryTyped]. */
    fun onWordBoundaryTyped() {
        if (!policy.canLearn) return
        onWordBoundaryTyped(inputConnection()?.getTextBeforeCursor(CONTEXT_CHARS, 0))
    }

    /**
     * Replaces the partial word with [word] and a space, and learns it. Nothing happens if
     * the text changed since the suggestions were made, or if text is selected: the
     * partial word could then be somewhere else, and the wrong letters would be deleted.
     */
    fun commitWord(word: String) {
        if (!policy.canSuggest) return
        val ic = inputConnection() ?: return
        val unchanged = shownFor != null &&
            ic.getTextBeforeCursor(CONTEXT_CHARS, 0)?.toString() == shownFor
        if (!unchanged || !ic.getSelectedText(0).isNullOrEmpty()) {
            clearSuggestions()
            return
        }
        ic.beginBatchEdit()
        if (currentWordLength > 0) ic.deleteSurroundingText(currentWordLength, 0)
        ic.commitText("$word ", 1)
        ic.endBatchEdit()
        onWordBoundaryTyped(ic.getTextBeforeCursor(CONTEXT_CHARS, 0))
        clearSuggestions()
    }

    /**
     * Commits the suggestion shown at a visual slot (for the suggestion gestures):
     * 0 = left chip (third best), 1 = centre chip (best), 2 = right chip (second best).
     */
    fun commitSuggestion(visualSlot: Int) {
        val rank = when (visualSlot) {
            0 -> 2
            1 -> 0
            2 -> 1
            else -> return
        }
        _suggestions.value.getOrNull(rank)?.let(::commitWord)
    }

    fun clearSuggestions() {
        _suggestions.value = emptyList()
        currentWordLength = 0
        shownFor = null
    }

    /** Deletes every learned word and pair, in memory and on disk. */
    fun clearLearnedData(): Job = scope.launch {
        personal.clear()
        _suggestions.value = emptyList()
    }

    fun destroy() {
        scope.cancel()
    }

    companion object {
        const val MAX_SUGGESTIONS = NextWordPredictor.MAX_SUGGESTIONS

        /** Enough text for the last two words; no more is ever read. */
        const val CONTEXT_CHARS = 120

        /** Reads `assets/predict/<language>.pack`; a missing or broken pack gives null. */
        private fun assetPackLoader(context: Context): (String) -> StarterPack? = { language ->
            try {
                context.assets.open("predict/$language.pack").use(StarterPack::read)
            } catch (e: Exception) {
                null
            }
        }
    }
}
