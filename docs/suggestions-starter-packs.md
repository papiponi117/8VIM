# Suggestion starter packs: sources and licences

8VIM's offline next-word suggestions start from a small **starter pack** per language and
then learn from what you type (on the device only). The packs ship inside the app in
`8vim/src/main/assets/predict/`. Each can be turned on or off on its own in
Settings › Suggestions. Nothing is downloaded: the app has no network permission.

A pack holds only words, word pairs and small counts (1 to 15, on a log scale). It holds
no sentences. It is built by `scripts/build_starter_pack.py`, which reads only the raw
sentence text of the sources and splits it into words the same way the keyboard does.

| Pack | File | Size | Words | Word pairs | Built from | Licence of the pack |
|------|------|------|-------|------------|------------|---------------------|
| English | `en.pack` | 145 KB | 9,804 | 13,513 | UD English-EWT | CC BY-SA 4.0 |
| Spanish | `es.pack` | 500 KB | 30,153 | 40,017 | UD Spanish-AnCora + UD Spanish-GSD | CC BY-SA 4.0 |

Words and pairs seen only once are left out, and each word keeps its 32 most common
followers.

## Sources

| Source | Version used | Licence | Text |
|--------|--------------|---------|------|
| [UD_English-EWT](https://github.com/UniversalDependencies/UD_English-EWT) | commit `491be06` (2026-11-10) | CC BY-SA 4.0 | English Web Treebank: weblogs, newsgroups, emails, reviews, Yahoo! Answers (217k words) |
| [UD_Spanish-AnCora](https://github.com/UniversalDependencies/UD_Spanish-AnCora) | commit `3ea1f74` (2026-11-10) | CC BY 4.0 | Spanish news text (AnCora) |
| [UD_Spanish-GSD](https://github.com/UniversalDependencies/UD_Spanish-GSD) | commit `1b694f5` (2026-11-10) | CC BY-SA 4.0 | Spanish web text (Google UD) |

Not used: UD_English-GUM, because it is licensed CC BY-NC-SA 4.0 (non-commercial).

Attribution and citations requested by the sources:

* Silveira, N., Dozat, T., de Marneffe, M.-C., Bowman, S., Connor, M., Bauer, J.,
  Manning, C. D. (2014). *A Gold Standard Dependency Corpus for English.* LREC 2014.
* Taulé, M., Martí, M. A., Recasens, M. (2008). *AnCora: Multilevel Annotated Corpora for
  Catalan and Spanish.* LREC 2008.
* Universal Dependencies, https://universaldependencies.org.

## Licence notes

The packs are counts derived from the texts above, so they are shared under the licence of
their sources: **CC BY-SA 4.0** (Spanish includes CC BY-SA text from GSD). This applies to
the two `.pack` files only; the code of 8VIM stays under the Apache License 2.0. The same
notice ships inside the app as `assets/predict/NOTICE.txt`.

## Rebuilding

```bash
git clone --depth 1 https://github.com/UniversalDependencies/UD_English-EWT
git clone --depth 1 https://github.com/UniversalDependencies/UD_Spanish-AnCora
git clone --depth 1 https://github.com/UniversalDependencies/UD_Spanish-GSD
python3 scripts/build_starter_pack.py --language en \
    --out 8vim/src/main/assets/predict/en.pack UD_English-EWT/*.conllu
python3 scripts/build_starter_pack.py --language es \
    --out 8vim/src/main/assets/predict/es.pack UD_Spanish-AnCora/*.conllu UD_Spanish-GSD/*.conllu
```

The script refuses to write a pack over 2 MB. `BundledPacksSpec` checks that the app reads
the shipped packs.
