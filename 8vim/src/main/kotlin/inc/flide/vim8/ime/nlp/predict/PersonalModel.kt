package inc.flide.vim8.ime.nlp.predict

import kotlin.math.pow

/**
 * The words this user taught the keyboard: how often each word was typed (in lowercase,
 * with the forms it was typed in, for capitalisation) and how often one word followed
 * another. Nothing else: no sentences, no order beyond pairs, no times beyond one decay
 * date for the whole table.
 *
 * Counts fade slowly: every day they are multiplied by [DAILY_DECAY] (they halve in about
 * a month and a half), and a count that falls below [MIN_COUNT] is dropped.
 */
class PersonalModel(
    private val store: PersonalStore = PersonalStore.NONE,
    private val today: () -> Long = { System.currentTimeMillis() / DAY_MS }
) {
    class Word(
        var count: Float,
        val forms: MutableMap<String, Float> = HashMap(),
        /** The key without accents, kept so prefix lookups need not recompute it. */
        val folded: String
    )

    private val words = HashMap<String, Word>()
    private val pairs = HashMap<String, HashMap<String, Float>>()
    private var lastDecayDay = today()
    private val lock = Any()

    /** Replaces everything in memory with what [store] holds. */
    fun load() = synchronized(lock) {
        val data = store.load()
        words.clear()
        pairs.clear()
        data.words.forEach { (key, word) ->
            words[key] = Word(word.count, HashMap(word.forms), TextContext.fold(key))
        }
        data.pairs.forEach { (previous, next) -> pairs[previous] = HashMap(next) }
        val savedDay = data.lastDecayDay
        lastDecayDay = savedDay ?: today()
        // Remember the day decay starts from, or every restart would start the clock again.
        if (savedDay == null) store.replaceAll(snapshot()) else decayIfDue()
    }

    /** Counts [committed]: the word, the form it was typed in, and the pair before it. */
    fun learn(committed: CommittedWord) = synchronized(lock) {
        if (!TextContext.isLearnable(committed.word)) return@synchronized
        decayIfDue()
        val key = TextContext.key(committed.word)
        val word = words.getOrPut(key) { Word(0f, folded = TextContext.fold(key)) }
        word.count += 1f
        // At the start of a sentence a capital says nothing about how the word is written.
        if (!committed.atSentenceStart || committed.word == committed.word.lowercase()) {
            word.forms.merge(committed.word, 1f, Float::plus)
            trimForms(word)
        }
        store.saveWord(key, word.count, word.forms)
        val previous = committed.previous ?: return@synchronized
        val next = pairs.getOrPut(previous) { HashMap() }
        val count = next.merge(key, 1f, Float::plus)!!
        store.savePair(previous, key, count)
    }

    fun wordCount(key: String): Float = synchronized(lock) { words[key]?.count ?: 0f }

    fun pairCount(previous: String, key: String): Float =
        synchronized(lock) { pairs[previous]?.get(key) ?: 0f }

    /** Words seen after [previous], with their counts. */
    fun followers(previous: String): Map<String, Float> =
        synchronized(lock) { pairs[previous]?.toMap() ?: emptyMap() }

    /** Words starting with [prefixKey], ignoring accents, with their counts. */
    fun wordsStartingWith(prefixKey: String): Map<String, Float> = synchronized(lock) {
        val prefix = TextContext.fold(prefixKey)
        words.filterValues { it.folded.startsWith(prefix) }.mapValues { it.value.count }
    }

    /** The form the user types [key] in most often, if they ever typed it. */
    fun usualForm(key: String): String? =
        synchronized(lock) { words[key]?.forms?.maxByOrNull { it.value }?.key }

    val size: Int get() = synchronized(lock) { words.size + pairs.values.sumOf { it.size } }

    /** Forgets everything, in memory and in the store. */
    fun clear() = synchronized(lock) {
        words.clear()
        pairs.clear()
        lastDecayDay = today()
        store.clear()
    }

    /** Applies the decay for every day since the last one. Returns true if it did. */
    fun decayIfDue(): Boolean = synchronized(lock) {
        val now = today()
        val days = now - lastDecayDay
        if (days <= 0) return@synchronized false
        val factor = DAILY_DECAY.pow(days.toFloat())
        val wordIterator = words.entries.iterator()
        while (wordIterator.hasNext()) {
            val word = wordIterator.next().value
            word.count *= factor
            if (word.count < MIN_COUNT) {
                wordIterator.remove()
            } else {
                word.forms.replaceAll { _, count -> count * factor }
                word.forms.values.removeAll { it < MIN_COUNT }
            }
        }
        val pairIterator = pairs.entries.iterator()
        while (pairIterator.hasNext()) {
            val next = pairIterator.next().value
            next.replaceAll { _, count -> count * factor }
            next.values.removeAll { it < MIN_COUNT }
            if (next.isEmpty()) pairIterator.remove()
        }
        lastDecayDay = now
        store.replaceAll(snapshot())
        true
    }

    fun snapshot(): PersonalData = synchronized(lock) {
        PersonalData(
            words = words.mapValues { (_, word) -> StoredWord(word.count, word.forms.toMap()) },
            pairs = pairs.mapValues { it.value.toMap() },
            lastDecayDay = lastDecayDay
        )
    }

    private fun trimForms(word: Word) {
        while (word.forms.size > MAX_FORMS) {
            word.forms.remove(word.forms.minBy { it.value }.key)
        }
    }

    companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
        const val DAILY_DECAY = 0.985f
        const val MIN_COUNT = 0.3f
        private const val MAX_FORMS = 3
    }
}

data class StoredWord(val count: Float, val forms: Map<String, Float>)

data class PersonalData(
    val words: Map<String, StoredWord> = emptyMap(),
    val pairs: Map<String, Map<String, Float>> = emptyMap(),
    val lastDecayDay: Long? = null
)

/** Where the personal counts are kept between runs. */
interface PersonalStore {
    fun load(): PersonalData
    fun saveWord(key: String, count: Float, forms: Map<String, Float>)
    fun savePair(previous: String, key: String, count: Float)
    fun replaceAll(data: PersonalData)

    /** Deletes every learned count, for good. */
    fun clear()

    companion object {
        val NONE = object : PersonalStore {
            override fun load() = PersonalData()
            override fun saveWord(key: String, count: Float, forms: Map<String, Float>) = Unit
            override fun savePair(previous: String, key: String, count: Float) = Unit
            override fun replaceAll(data: PersonalData) = Unit
            override fun clear() = Unit
        }
    }
}
