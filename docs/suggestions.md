# Offline next-word suggestions

8VIM can suggest the next word, or finish the word you are typing, without any network.
It is off by default: Settings › Suggestions › Show suggestions.

## How it works

- **Starter packs.** These are small built-in lists of words and word pairs for English
  and Spanish, each switchable on its own. Sources and licences are in
  [suggestions-starter-packs.md](suggestions-starter-packs.md).
- **Personal counts.** When you finish a word with a space or punctuation, or tap a
  suggestion, 8VIM adds 1 to that word and to the pair *previous word → word*. Counts are
  kept in lowercase. Each word also remembers how you usually capitalise it (`iPhone`,
  `NASA`, `María`). A capital that only appears at the start of a sentence is not counted.
- **Accents.** Typing a word without its accents still finds it, so `dias` offers `días`
  and `ano` offers `año`. Words are still counted and shown with their accents, so
  `si` and `sí` stay two different words.
- **Ranking.** A candidate's score is its starter count plus 3 × its personal count
  (`NextWordPredictor.PERSONAL_WEIGHT`). Words that followed the previous word come
  first. Common words starting with what you have typed fill the remaining places. You
  get at most 3 suggestions.
- **Capitals in suggestions.** Suggestions follow what you typed: all caps if you typed
  two or more capitals, a capital first letter at the start of a sentence or after a
  typed capital, and otherwise your usual form of the word.
- **Slow forgetting.** Once a day, every personal count is multiplied by 0.985, which
  halves it in about 46 days. Counts below 0.3 are deleted.
- **Speed.** A lookup takes a median of about 0.2 ms and a 95th percentile of about
  1.3 ms with a 40,000-word pack and 20,000 learned pairs. The unit test requires under
  5 ms.

## Privacy

- The app has **no INTERNET permission**, and there is no telemetry or cloud. Packs ship
  inside the APK.
- Nothing is suggested or learned in:
  - password fields (text, visible, web and number passwords);
  - fields with `TYPE_TEXT_FLAG_NO_SUGGESTIONS`;
  - fields with `IME_FLAG_NO_PERSONALIZED_LEARNING`. Browsers set this flag in incognito
    tabs, and it is the only incognito signal Android gives a keyboard. 8VIM has no
    incognito mode of its own;
  - web address and email address fields, where suggestions get in the way;
  - fields that are not text (numbers, phone numbers, dates). This also applies when the
    circle is used in a number field.

  See `SuggestionPolicy`.
- Only words, word pairs, counts and capital forms are stored, in the private database
  `personal_words.db`. Whole sentences are never stored. The keyboard reads at most 120
  characters before the cursor to find the last two words.
- **Learn from my typing** off: the starter packs still suggest, but nothing new is
  stored.
- **Clear learned data** closes and deletes the database file, together with the old
  `word_frequency.db` from the earlier single-word prediction, and empties the counts in
  memory.

The earlier word-frequency prediction was replaced because it learned every word without
these checks.

## Tapping a suggestion

The half-typed word is only replaced if the text before the cursor is still what the
suggestions were made for and nothing is selected. Otherwise the tap does nothing, so a
late tap can never delete the wrong letters. Suggestions are hidden while text is
selected.

## On the floating circle

The chips sit above, left or right of the circle (a setting). If that side has no room,
they move to the opposite side so they never cover the circle. While they are visible
they are part of the window's touchable region. After the idle time you choose
(default 4 s, 0 = never) they fade out and stop taking touches.

## Known limits and trade-offs

- **Next-word pairs come from a small text.** The 50,000-word frequency lists complete
  half-typed words well, but they hold no word pairs. Next-word suggestions come from
  the smaller treebank text (about 217k English words) until the keyboard has learned
  yours.
- **No word filter.** The frequency lists come from film subtitles and include slang and
  swear words. They are kept on purpose.
- **No language detection.** Both packs are searched when both are on.
- **Chips inside the touch zone.** In the EXTENDED touch zone, a chip that lies inside
  the zone takes a tap there instead of the circle. Chips are only there while visible,
  so set a fade time if this gets in the way.
- **Learning point.** Learning happens when the keyboard types a space or punctuation.
  Text pasted, or typed by another keyboard, is not learned.
- **Out of scope:** autocorrect, emoji suggestions, neural or cloud models, and any
  change to gesture typing.
