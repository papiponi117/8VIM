package inc.flide.vim8.ime.nlp.predict

import java.text.Normalizer
import java.util.Locale

/** Marks "start of a sentence" where a previous word would go. Never shown or typed. */
const val SENTENCE_START = "\u0002"

/** Longest word that is learned or suggested; longer runs are not words (links, codes). */
const val MAX_WORD_LENGTH = 40

/**
 * Where the cursor is, in words.
 *
 * @property previous lowercase word before the cursor in the same sentence, [SENTENCE_START]
 *   at the start of a sentence, or null when there is no usable context (after a comma,
 *   a number, an emoji, ...).
 * @property prefix the part of a word typed so far, as typed (may be empty).
 */
data class WordContext(val previous: String?, val prefix: String) {
    val atSentenceStart: Boolean get() = previous == SENTENCE_START
}

/** A word the user just finished, as typed, with the word before it (lowercase). */
data class CommittedWord(val previous: String?, val word: String) {
    val atSentenceStart: Boolean get() = previous == SENTENCE_START
}

/**
 * Reads words out of the text before the cursor. Only the last two words are ever looked
 * at; nothing else of the text is kept.
 */
object TextContext {
    private val SENTENCE_ENDS = setOf('.', '!', '?', '\n', '…', '¡', '¿')

    fun isWordChar(c: Char): Boolean = c.isLetter() || c.isDigit() || c == '\'' ||
        c == '’' || c == '-'

    /** Lowercase key used for counting; curly apostrophes count as straight ones. */
    fun key(word: String): String = word.replace('’', '\'').lowercase(Locale.ROOT)

    private val MARKS = Regex("\\p{M}+")

    /**
     * [key] without accents, for matching what was typed: `dias` finds `días`, `ano` finds
     * `año`. Words are still counted and shown with their accents.
     */
    fun fold(key: String): String {
        if (key.all { it.code < 0x80 }) return key
        return MARKS.replace(Normalizer.normalize(key, Normalizer.Form.NFD), "")
    }

    /** Whether [key] starts with what was typed, ignoring accents; see [fold]. */
    fun startsWithFolded(key: String, foldedPrefix: String): Boolean =
        foldedPrefix.isEmpty() || fold(key).startsWith(foldedPrefix)

    /** A run of word characters that may be learned or suggested. */
    fun isLearnable(word: String): Boolean = word.isNotEmpty() &&
        word.length <= MAX_WORD_LENGTH &&
        word.any { it.isLetter() } &&
        word.none { it.isDigit() } &&
        word.first().isLetter()

    fun parse(textBeforeCursor: CharSequence): WordContext {
        val text = textBeforeCursor
        var start = text.length
        while (start > 0 && isWordChar(text[start - 1])) start--
        // A word starts with a letter: drop leading apostrophes or dashes ("'tis" is rare).
        while (start < text.length && !text[start].isLetterOrDigit()) start++
        val prefix = text.substring(start, text.length)
        return WordContext(previousWord(text, start), prefix)
    }

    /**
     * The word that was just finished when the keyboard typed the last character of
     * [textBeforeCursor] (a space or punctuation), or null if there is none to learn.
     */
    fun committedWord(textBeforeCursor: CharSequence): CommittedWord? {
        val text = textBeforeCursor
        if (text.isEmpty() || isWordChar(text[text.length - 1])) return null
        val end = text.length - 1
        var start = end
        while (start > 0 && isWordChar(text[start - 1])) start--
        while (start < end && !text[start].isLetterOrDigit()) start++
        var wordEnd = end
        while (wordEnd > start && !text[wordEnd - 1].isLetterOrDigit()) wordEnd--
        val word = text.substring(start, wordEnd)
        if (!isLearnable(word)) return null
        return CommittedWord(previousWord(text, start), word)
    }

    private fun previousWord(text: CharSequence, wordStart: Int): String? {
        var i = wordStart
        while (i > 0 && (text[i - 1] == ' ' || text[i - 1] == '\t')) i--
        if (i == 0) return SENTENCE_START
        val c = text[i - 1]
        if (c in SENTENCE_ENDS) return SENTENCE_START
        if (!isWordChar(c) || i == wordStart) return null
        var start = i
        while (start > 0 && isWordChar(text[start - 1])) start--
        while (start < i && !text[start].isLetterOrDigit()) start++
        var end = i
        while (end > start && !text[end - 1].isLetterOrDigit()) end--
        val word = text.substring(start, end)
        return if (isLearnable(word)) key(word) else null
    }
}
