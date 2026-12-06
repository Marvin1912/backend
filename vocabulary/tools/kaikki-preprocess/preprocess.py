#!/usr/bin/env python3
"""Preprocesses the English kaikki.org dictionary (JSONL) into a compact file for the vocabulary app.

Output: gzip-compressed JSONL, first line ``{"_meta": {...}}``, then one line per word with all
parts of speech merged. The format is the contract with the Java import (backend#292); see README.md.
"""

import argparse
import datetime
import gzip
import hashlib
import json
import os
import re
import shutil
import sys
import tempfile
import time

from article import choose_ipa, resolve_article

FORMAT_VERSION = 1
SUGGEST_POS = {"noun", "verb", "adj", "adv"}
NOT_SUGGESTABLE_TAGS = {"form-of", "alt-of", "misspelling", "obsolete", "archaic", "rare", "abbreviation", "initialism", "acronym"}
FORM_OF_TAG = "form-of"
GERMAN = "de"
PROGRESS_EVERY = 100_000
WORD_SEPARATORS = re.compile(r"[ -]")


class NonAdjacentWordError(Exception):
    """Raised when the lines of one word are not consecutive in the input."""


def _lang_code(translation):
    return translation.get("lang_code") or translation.get("code")


def _example(sense):
    for example in sense.get("examples") or []:
        if example.get("type") == "example" and example.get("text"):
            return example["text"]
    return None


class _EntryBuilder:

    def __init__(self, pos):
        self.pos = pos
        self.ipa = None
        self.etymologies = []
        self.senses = []
        self.translations_de = []
        self._seen_de = set()

    def add_german(self, translation):
        word = translation.get("word")
        key = (word, translation.get("sense"))
        if not word or key in self._seen_de:
            return
        self._seen_de.add(key)
        self.translations_de.append({"word": word, "sense": translation.get("sense"), "tags": translation.get("tags") or []})

    def has_regular_sense(self):
        return any(FORM_OF_TAG not in s["tags"] for s in self.senses)

    def is_suggestable(self):
        return self.pos in SUGGEST_POS and any(not (set(s["tags"]) & NOT_SUGGESTABLE_TAGS) for s in self.senses)

    def to_dict(self, with_etymology):
        etymology = "\n\n".join(self.etymologies) if with_etymology and self.etymologies else None
        return {"pos": self.pos, "ipa": self.ipa, "etymology": etymology,
                "senses": self.senses, "translations_de": self.translations_de}


def _article(word, usable, article_lookup):
    """Article for nouns: own IPA, else IPA of another part of speech, else article of the first word of a phrase."""
    noun = next((e for e in usable if e.pos == "noun"), None)
    if noun is None or not noun.has_regular_sense():
        return None
    ipa = noun.ipa or next((e.ipa for e in usable if e.ipa), None)
    article = resolve_article(ipa)
    if article is None and ipa is None and article_lookup is not None and WORD_SEPARATORS.search(word):
        first = WORD_SEPARATORS.split(word, maxsplit=1)[0]
        article = article_lookup(first) or article_lookup(first.lower())
    return article


def build_word(word, objs, with_etymology=False, frequency_fn=None, article_lookup=None):
    """Merges all kaikki lines of one word into one output record, or returns None if nothing is usable.

    ``article_lookup`` maps a single word to its article; it is used for multi-word nouns without IPA.
    """
    entries = {}
    translation_count = 0
    languages = set()
    for obj in objs:
        entry = entries.get(obj.get("pos"))
        if entry is None:
            entry = entries[obj.get("pos")] = _EntryBuilder(obj.get("pos"))
        if entry.ipa is None:
            entry.ipa = choose_ipa(obj.get("sounds"))
        etymology = obj.get("etymology_text")
        if etymology and etymology not in entry.etymologies:
            entry.etymologies.append(etymology)

        translations = []
        for sense in obj.get("senses") or []:
            translations.extend(sense.get("translations") or [])
            glosses = sense.get("glosses") or []
            if glosses:
                entry.senses.append({"gloss": glosses[-1], "example": _example(sense), "tags": sense.get("tags") or []})
        translations.extend(obj.get("translations") or [])

        for translation in translations:
            code = _lang_code(translation)
            translation_count += 1
            languages.add(code)
            if code == GERMAN:
                entry.add_german(translation)

    usable = [e for e in entries.values() if e.senses]
    if not usable:
        return None

    article = _article(word, usable, article_lookup)
    return {
        "word": word,
        "article": article,
        "suggestable": any(e.is_suggestable() for e in usable),
        "translation_count": translation_count,
        "translation_lang_count": len(languages - {None}),
        "sense_count": sum(1 for e in usable for s in e.senses if FORM_OF_TAG not in s["tags"]),
        "frequency": frequency_fn(word) if frequency_fn else None,
        "entries": [e.to_dict(with_etymology) for e in usable],
    }


def _open_input(path):
    return gzip.open(path, "rb") if path.endswith(".gz") else open(path, "rb")


def _group_lines(path, stats, digest):
    """Yields (word, [objs]) for consecutive English lines of the same word."""
    seen = set()
    current_word = None
    current = []
    with _open_input(path) as f:
        for raw in f:
            digest.update(raw)
            stats["lines_read"] += 1
            try:
                obj = json.loads(raw)
            except ValueError:
                stats["skipped_lines"] += 1
                continue
            if obj.get("lang_code") != "en":
                stats["non_english_lines"] += 1
                continue
            word = obj.get("word")
            if word != current_word:
                if current:
                    yield current_word, current
                if word in seen:
                    raise NonAdjacentWordError(f"lines of '{word}' are not consecutive (line {stats['lines_read']})")
                seen.add(word)
                current_word = word
                current = []
            current.append(obj)
    if current:
        yield current_word, current


def collect_articles(path):
    """First pass: article of every single word that has an IPA transcription (any part of speech)."""
    articles = {}
    stats = {"lines_read": 0, "skipped_lines": 0, "non_english_lines": 0}
    for word, objs in _group_lines(path, stats, hashlib.sha256()):
        if WORD_SEPARATORS.search(word):
            continue
        article = resolve_article(choose_ipa([s for o in objs for s in o.get("sounds") or []]))
        if article is not None:
            articles[word] = article
            articles.setdefault(word.lower(), article)
    return articles


def _frequency_fn():
    try:
        from wordfreq import zipf_frequency
    except ImportError:
        sys.exit("--with-frequency needs the 'wordfreq' package: pip install wordfreq")
    return lambda word: zipf_frequency(word, "en") or None


def run(input_path, output_path, with_etymology=False, with_frequency=False, generated_at=None, progress=False):
    """Processes ``input_path`` and writes the compact file to ``output_path``. Returns the header dict."""
    stats = {"lines_read": 0, "skipped_lines": 0, "non_english_lines": 0, "words_written": 0, "words_dropped": 0,
             "suggestable": 0, "with_article": 0, "with_translations_de": 0}
    digest = hashlib.sha256()
    frequency_fn = _frequency_fn() if with_frequency else None
    started = time.monotonic()
    article_lookup = collect_articles(input_path).get
    if progress:
        print(f"pass 1 (articles) done, {time.monotonic() - started:.0f}s", file=sys.stderr)

    out_dir = os.path.dirname(os.path.abspath(output_path))
    with tempfile.NamedTemporaryFile(dir=out_dir, suffix=".body.gz", delete=False) as body_file:
        body_path = body_file.name
    try:
        with gzip.open(body_path, "wt", encoding="utf-8") as body:
            for word, objs in _group_lines(input_path, stats, digest):
                record = build_word(word, objs, with_etymology, frequency_fn, article_lookup)
                if record is None:
                    stats["words_dropped"] += 1
                    continue
                body.write(json.dumps(record, ensure_ascii=False) + "\n")
                stats["words_written"] += 1
                stats["suggestable"] += record["suggestable"]
                stats["with_article"] += record["article"] is not None
                stats["with_translations_de"] += any(e["translations_de"] for e in record["entries"])
                if progress and stats["words_written"] % PROGRESS_EVERY == 0:
                    print(f"{stats['words_written']:>9} words, {time.monotonic() - started:.0f}s", file=sys.stderr)

        header = {"_meta": {
            "format_version": FORMAT_VERSION,
            "source_file": os.path.basename(input_path),
            "source_sha256": digest.hexdigest(),
            "generated_at": generated_at or datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            "word_count": stats["words_written"],
            "options": {"etymology": with_etymology, "frequency": with_frequency},
            "stats": stats,
        }}
        # header and body are two gzip members; concatenated they form one valid gzip stream
        with open(output_path, "wb") as out:
            with gzip.GzipFile(fileobj=out, mode="wb", mtime=0) as head:
                head.write((json.dumps(header, ensure_ascii=False) + "\n").encode("utf-8"))
            with open(body_path, "rb") as body:
                shutil.copyfileobj(body, out)
    finally:
        os.remove(body_path)
    return header


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--input", required=True, help="kaikki.org English JSONL (.jsonl or .jsonl.gz)")
    parser.add_argument("--output", required=True, help="output file, e.g. dictionary-en-v1.jsonl.gz")
    parser.add_argument("--with-etymology", action="store_true", help="include etymology texts")
    parser.add_argument("--with-frequency", action="store_true", help="fill 'frequency' with wordfreq zipf values")
    args = parser.parse_args()

    started = time.monotonic()
    header = run(args.input, args.output, args.with_etymology, args.with_frequency, progress=True)
    meta = header["_meta"]
    print(json.dumps(meta["stats"], indent=2), file=sys.stderr)
    print(f"runtime {time.monotonic() - started:.0f}s, input {os.path.getsize(args.input) / 1e6:.0f} MB, "
          f"output {os.path.getsize(args.output) / 1e6:.1f} MB", file=sys.stderr)


if __name__ == "__main__":
    main()
