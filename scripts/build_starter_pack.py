#!/usr/bin/env python3
"""Builds an 8VIM starter pack (offline next-word counts) from open-licensed text.

Input: Universal Dependencies treebanks in CoNLL-U format. Only the raw sentence lines
("# text = ...") are read, and they are split into words the same way the keyboard does
(see TextContext.kt), so the counts match what the keyboard sees while you type.

Optionally, word frequency lists ("word count" per line, such as FrequencyWords) add
words the treebanks lack. They hold single words only, so they raise word counts but
never add word pairs. Their counts are scaled to the size of the treebank text so both
sources weigh the same.

Output: the binary format read by StarterPack.kt (version 1).

Usage:
    python3 scripts/build_starter_pack.py --language en \\
        --out 8vim/src/main/assets/predict/en.pack \\
        --frequency-list path/to/en_50k.txt  path/to/*.conllu

The sources and their licences are listed in docs/suggestions-starter-packs.md.
"""

import argparse
import collections
import math
import struct
import sys

SENTENCE_START = "\u0002"
MAX_WORD_LENGTH = 40
SENTENCE_ENDS = set(".!?\n…¡¿")
MAX_SCORE = 15
MAX_FOLLOWERS = 32
MAX_PACK_BYTES = 2 * 1024 * 1024


def is_word_char(c):
    return c.isalpha() or c.isdigit() or c in "'’-"


def key(word):
    return word.replace("’", "'").lower()


def is_learnable(word):
    return (
        0 < len(word) <= MAX_WORD_LENGTH
        and any(c.isalpha() for c in word)
        and not any(c.isdigit() for c in word)
        and word[0].isalpha()
        # Keep to characters Java and Python lowercase the same way, one for one, and to
        # the Basic Multilingual Plane (Java's writeUTF differs above it).
        and all(len(c.lower()) == 1 and ord(c) < 0x10000 for c in word)
    )


def words_with_context(sentence):
    """Yields (previous_key_or_None, word) like TextContext.committedWord does."""
    previous = SENTENCE_START
    i, n = 0, len(sentence)
    while i < n:
        c = sentence[i]
        if c in " \t":
            i += 1
            continue
        if is_word_char(c):
            start = i
            while i < n and is_word_char(sentence[i]):
                i += 1
            s, e = start, i
            while s < e and not sentence[s].isalnum():
                s += 1
            while e > s and not sentence[e - 1].isalnum():
                e -= 1
            word = sentence[s:e]
            if is_learnable(word):
                yield previous, word
                previous = key(word)
            else:
                previous = None
            continue
        previous = SENTENCE_START if c in SENTENCE_ENDS else None
        i += 1


def quantize(count):
    if count <= 0:
        return 0
    return max(1, min(MAX_SCORE, math.floor(math.log2(count) + 0.5) + 1))


def write_utf(out, text):
    data = text.encode("utf-8")
    out += struct.pack(">H", len(data))
    out += data


def write_varint(out, value):
    while value & ~0x7F:
        out.append((value & 0x7F) | 0x80)
        value >>= 7
    out.append(value)


def read_frequency_list(path):
    """Reads "word count" lines; yields (word, count) for words the keyboard can learn."""
    with open(path, encoding="utf-8") as f:
        for line in f:
            parts = line.split()
            if len(parts) != 2 or not parts[1].isdigit():
                continue
            if is_learnable(parts[0]):
                yield parts[0], int(parts[1])


def build(language, paths, min_word_count, min_pair_count, frequency_lists=()):
    word_counts = collections.Counter()
    form_counts = collections.defaultdict(collections.Counter)
    pair_counts = collections.defaultdict(collections.Counter)
    sentences = 0
    for path in paths:
        with open(path, encoding="utf-8") as f:
            for line in f:
                if not line.startswith("# text = "):
                    continue
                sentences += 1
                for previous, word in words_with_context(line[len("# text = "):].rstrip("\n")):
                    k = key(word)
                    word_counts[k] += 1
                    # A capital at the start of a sentence says nothing about the word.
                    if previous != SENTENCE_START or word == word.lower():
                        form_counts[k][word] += 1
                    if previous is not None:
                        pair_counts[previous][k] += 1

    scores = {k: quantize(n) for k, n in word_counts.items() if n >= min_word_count}

    # Frequency lists: scale their counts to the treebank's size, keep every word at least
    # at the lowest score, and keep the higher score when both sources have a word.
    listed = 0
    treebank_words = sum(word_counts.values())
    for path in frequency_lists:
        entries = collections.Counter()
        for word, n in read_frequency_list(path):
            entries[key(word)] += n
            # The lists are lowercase: only use their form when the treebanks have none.
            if key(word) not in form_counts:
                form_counts[key(word)][word] += 1
        total = sum(entries.values())
        scale = treebank_words / total if total else 0.0
        for k, n in entries.items():
            scores[k] = max(scores.get(k, 0), quantize(n * scale), 1)
        listed += len(entries)

    kept = sorted(scores)
    index = {k: i for i, k in enumerate(kept)}

    def form(k):
        forms = form_counts.get(k)
        return forms.most_common(1)[0][0] if forms else k

    out = bytearray(b"8VNW")
    out.append(1)
    write_utf(out, language)
    write_varint(out, len(kept))
    for k in kept:
        write_utf(out, form(k))
        out.append(scores[k])

    contexts = []
    for previous, followers in pair_counts.items():
        if previous != SENTENCE_START and previous not in index:
            continue
        best = [
            (k, n) for k, n in followers.most_common()
            if n >= min_pair_count and k in index
        ][:MAX_FOLLOWERS]
        if best:
            contexts.append((previous, best))
    contexts.sort(key=lambda c: -1 if c[0] == SENTENCE_START else index[c[0]])
    write_varint(out, len(contexts))
    pairs = 0
    for previous, best in contexts:
        write_varint(out, 0 if previous == SENTENCE_START else index[previous] + 1)
        write_varint(out, len(best))
        for k, n in best:
            write_varint(out, index[k])
            out.append(quantize(n))
            pairs += 1

    stats = {
        "sentences": sentences,
        "running words": treebank_words,
        "frequency-list words": listed,
        "distinct words": len(word_counts),
        "words kept": len(kept),
        "pairs kept": pairs,
        "bytes": len(out),
    }
    return bytes(out), stats


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--language", required=True)
    parser.add_argument("--out", required=True)
    parser.add_argument("--min-word-count", type=int, default=2)
    parser.add_argument("--min-pair-count", type=int, default=2)
    parser.add_argument(
        "--frequency-list", action="append", default=[],
        help='"word count" lines; may be given more than once'
    )
    parser.add_argument("conllu", nargs="+")
    args = parser.parse_args()

    data, stats = build(
        args.language, args.conllu, args.min_word_count, args.min_pair_count,
        args.frequency_list
    )
    if len(data) > MAX_PACK_BYTES:
        sys.exit(f"Pack is {len(data)} bytes, over the {MAX_PACK_BYTES} byte limit")
    with open(args.out, "wb") as f:
        f.write(data)
    for name, value in stats.items():
        print(f"{name}: {value}")


if __name__ == "__main__":
    main()
