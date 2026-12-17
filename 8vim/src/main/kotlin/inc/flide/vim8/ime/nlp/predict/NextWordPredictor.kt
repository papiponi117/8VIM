package inc.flide.vim8.ime.nlp.predict

import java.util.Locale

/** How much one personal use counts against one starter pseudo-count. */
const val PERSONAL_WEIGHT = 3f

/**
 * Offline next-word suggestions from two layers of counts: the starter packs that are
 * turned on, and the [personal] counts learned on this device.
 *
 * A word's score is its starter pseudo-count plus [PERSONAL_WEIGHT] times its personal
 * count. Words seen after the previous word come first (best score first); the rest is
 * filled with the most common words that match what is typed so far.
 */
class NextWordPredictor(
    private val personal: PersonalModel,
    @Volatile var packs: List<StarterPack> = emptyList()
) {
    fun suggest(context: WordContext, limit: Int = MAX_SUGGESTIONS): List<String> {
        val prefix = context.prefix
        if (prefix.isNotEmpty() && !TextContext.isLearnable(prefix)) return emptyList()
        val prefixKey = TextContext.key(prefix)
        val foldedPrefix = TextContext.fold(prefixKey)
        val packs = packs

        val chosen = LinkedHashSet<String>()
        context.previous?.let { previous ->
            val scores = HashMap<String, Float>()
            for (pack in packs) {
                for ((index, score) in pack.followers(previous)) {
                    val key = pack.key(index)
                    if (TextContext.startsWithFolded(key, foldedPrefix)) {
                        scores.merge(key, score.toFloat(), Float::plus)
                    }
                }
            }
            personal.followers(previous).forEach { (key, count) ->
                if (TextContext.startsWithFolded(key, foldedPrefix)) {
                    scores.merge(key, PERSONAL_WEIGHT * count, Float::plus)
                }
            }
            chosen += best(scores, prefixKey, limit)
        }

        if (chosen.size < limit) {
            val scores = HashMap<String, Float>()
            for (pack in packs) {
                for (index in pack.wordsStartingWith(prefixKey)) {
                    scores.merge(pack.key(index), pack.wordScore(index).toFloat(), Float::plus)
                }
            }
            personal.wordsStartingWith(prefixKey).forEach { (key, count) ->
                scores.merge(key, PERSONAL_WEIGHT * count, Float::plus)
            }
            chosen.forEach { scores.remove(it) }
            chosen += best(scores, prefixKey, limit - chosen.size)
        }
        return chosen.map { display(it, context) }
    }

    /** Learns [committed] into the personal counts. */
    fun learn(committed: CommittedWord) = personal.learn(committed)

    private fun best(scores: Map<String, Float>, prefixKey: String, limit: Int): List<String> =
        scores.entries
            .asSequence()
            .filter { it.key != prefixKey && it.value > 0f }
            .sortedWith(
                compareByDescending<Map.Entry<String, Float>> { it.value }.thenBy { it.key }
            )
            .take(limit)
            .map { it.key }
            .toList()

    /** The word in the user's usual capitalisation, adjusted to what they started typing. */
    private fun display(key: String, context: WordContext): String {
        val usual = personal.usualForm(key)
            ?: packs.firstNotNullOfOrNull { pack ->
                pack.indexOf(key).takeIf { it >= 0 }?.let(pack::form)
            }
            ?: key
        val prefix = context.prefix
        return when {
            prefix.length >= 2 && prefix.all { !it.isLetter() || it.isUpperCase() } ->
                usual.uppercase(Locale.ROOT)
            prefix.isNotEmpty() && prefix.first().isUpperCase() -> usual.capitalized()
            prefix.isEmpty() && context.atSentenceStart -> usual.capitalized()
            else -> usual
        }
    }

    private fun String.capitalized(): String =
        replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

    companion object {
        const val MAX_SUGGESTIONS = 3
    }
}
