package inc.flide.vim8.ime.nlp.predict

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Read-only word and word-pair counts for one language, built offline from open-licensed
 * text (see `docs/suggestions-starter-packs.md` and `scripts/build_starter_pack.py`).
 *
 * Counts are stored as small pseudo-counts ([quantize]: 1 to 15, on a log scale), so a
 * word the user typed a few times (each personal use weighs [PERSONAL_WEIGHT]) can outrank
 * a word that is merely common in the starter text.
 *
 * File format, version 1 (all integers unsigned LEB128 "varints" unless noted):
 * ```
 * "8VNW"  u8 version  utf language
 * varint wordCount   then per word: utf form, u8 pseudo-count   (sorted by key)
 * varint prevCount   then per previous word: varint (index + 1, 0 = sentence start),
 *                    varint followerCount, then per follower: varint index, u8 pseudo-count
 * ```
 * `utf` is Java's DataOutput.writeUTF (2-byte length, then UTF-8 for these words).
 */
class StarterPack private constructor(
    val language: String,
    private val keys: Array<String>,
    private val forms: Array<String>,
    private val wordScores: ByteArray,
    /** Per previous word (index, or -1 for sentence start): index * 16 + score, best first. */
    private val followers: Map<Int, IntArray>
) {
    /** Most common words first, for suggestions with no prefix and no context. */
    private val topWords: IntArray = keys.indices
        .sortedByDescending { wordScores[it] }
        .take(TOP_WORDS)
        .toIntArray()

    /** Keys without accents, and word indices sorted by them, for [wordsStartingWith]. */
    private val foldedKeys: Array<String> = Array(keys.size) { TextContext.fold(keys[it]) }
    private val byFolded: IntArray = keys.indices.sortedBy { foldedKeys[it] }.toIntArray()

    val wordCount: Int get() = keys.size

    fun indexOf(key: String): Int = keys.binarySearch(key).let { if (it >= 0) it else -1 }

    fun key(index: Int): String = keys[index]
    fun form(index: Int): String = forms[index]
    fun wordScore(index: Int): Int = wordScores[index].toInt()

    /** Followers of [previousKey] (or [SENTENCE_START]) as (index, pseudo-count), best first. */
    fun followers(previousKey: String): List<Pair<Int, Int>> {
        val previous = if (previousKey == SENTENCE_START) -1 else indexOf(previousKey)
        if (previous == -1 && previousKey != SENTENCE_START) return emptyList()
        val packed = followers[previous] ?: return emptyList()
        return packed.map { (it ushr 4) to (it and 0xF) }
    }

    fun followerScore(previousKey: String, key: String): Int {
        val index = indexOf(key)
        if (index < 0) return 0
        return followers(previousKey).firstOrNull { it.first == index }?.second ?: 0
    }

    /**
     * Indices of words whose key starts with [prefixKey], ignoring accents (see
     * [TextContext.fold]); the most common words if it is empty.
     */
    fun wordsStartingWith(prefixKey: String): IntArray {
        if (prefixKey.isEmpty()) return topWords
        val prefix = TextContext.fold(prefixKey)
        // First position whose folded key is not less than the prefix.
        var low = 0
        var high = byFolded.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (foldedKeys[byFolded[mid]] < prefix) low = mid + 1 else high = mid
        }
        var end = low
        while (end < byFolded.size && foldedKeys[byFolded[end]].startsWith(prefix)) end++
        return byFolded.copyOfRange(low, end)
    }

    companion object {
        private val MAGIC =
            byteArrayOf('8'.code.toByte(), 'V'.code.toByte(), 'N'.code.toByte(), 'W'.code.toByte())
        const val VERSION = 1
        const val MAX_SCORE = 15
        private const val TOP_WORDS = 64

        /** Pseudo-count for a raw corpus count: 1 for a single sighting, up to 15. */
        fun quantize(count: Long): Int = if (count <= 0) {
            0
        } else {
            (ln(count.toDouble()) / ln(2.0)).roundToInt().plus(1)
                .coerceIn(1, MAX_SCORE)
        }

        fun read(input: InputStream): StarterPack {
            val data = DataInputStream(input.buffered())
            val magic = ByteArray(4).also { data.readFully(it) }
            if (!magic.contentEquals(MAGIC)) throw IOException("Not a starter pack")
            val version = data.readUnsignedByte()
            if (version != VERSION) throw IOException("Unsupported starter pack $version")
            val language = data.readUTF()
            val count = data.readVarint()
            val forms = Array(count) { "" }
            val keys = Array(count) { "" }
            val scores = ByteArray(count)
            for (i in 0 until count) {
                forms[i] = data.readUTF()
                keys[i] = TextContext.key(forms[i])
                scores[i] = data.readUnsignedByte().coerceIn(0, MAX_SCORE).toByte()
                if (i > 0 && keys[i] <= keys[i - 1]) throw IOException("Words not sorted")
            }
            val previousCount = data.readVarint()
            val followers = HashMap<Int, IntArray>(previousCount * 2)
            repeat(previousCount) {
                val previous = data.readVarint() - 1
                val size = data.readVarint()
                val packed = IntArray(size) {
                    val index = data.readVarint()
                    if (index >= count) throw IOException("Bad word index")
                    index * 16 + data.readUnsignedByte().coerceIn(0, MAX_SCORE)
                }
                followers[previous] = packed.sortedByDescending { it and 0xF }.toIntArray()
            }
            return StarterPack(language, keys, forms, scores, followers)
        }

        /**
         * Writes a pack from raw corpus counts (used by tests; the build script writes the
         * same format). [pairs] uses [SENTENCE_START] for the start of a sentence.
         */
        fun write(
            output: OutputStream,
            language: String,
            words: Map<String, Long>,
            pairs: Map<String, Map<String, Long>>,
            maxFollowers: Int = 32
        ) {
            val sorted = words.keys.sortedBy { TextContext.key(it) }
            val index = sorted.withIndex().associate { TextContext.key(it.value) to it.index }
            val data = DataOutputStream(output)
            data.write(MAGIC)
            data.writeByte(VERSION)
            data.writeUTF(language)
            data.writeVarint(sorted.size)
            for (form in sorted) {
                data.writeUTF(form)
                data.writeByte(quantize(words.getValue(form)))
            }
            val usable = pairs.filterKeys { it == SENTENCE_START || TextContext.key(it) in index }
            data.writeVarint(usable.size)
            for ((previous, next) in usable) {
                val previousIndex = if (previous == SENTENCE_START) {
                    -1
                } else {
                    index.getValue(
                        TextContext.key(previous)
                    )
                }
                val kept = next.entries
                    .filter { TextContext.key(it.key) in index }
                    .sortedByDescending { it.value }
                    .take(maxFollowers)
                data.writeVarint(previousIndex + 1)
                data.writeVarint(kept.size)
                for ((word, pairCount) in kept) {
                    data.writeVarint(index.getValue(TextContext.key(word)))
                    data.writeByte(quantize(pairCount))
                }
            }
            data.flush()
        }

        private fun DataInputStream.readVarint(): Int {
            var result = 0
            var shift = 0
            while (true) {
                val b = readUnsignedByte()
                result = result or ((b and 0x7F) shl shift)
                if (b and 0x80 == 0) return result
                shift += 7
                if (shift > 28) throw IOException("Varint too long")
            }
        }

        private fun DataOutputStream.writeVarint(value: Int) {
            var v = value
            while (v and 0x7F.inv() != 0) {
                writeByte((v and 0x7F) or 0x80)
                v = v ushr 7
            }
            writeByte(v)
        }
    }
}
