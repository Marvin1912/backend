import gzip
import json
import os
import tempfile
import unittest

from preprocess import NonAdjacentWordError, build_word, run

FIXTURES = os.path.join(os.path.dirname(__file__), "fixtures")
GENERATED_AT = "2026-12-06T00:00:00Z"


def read_jsonl_gz(path):
    with gzip.open(path, "rt", encoding="utf-8") as f:
        return [json.loads(line) for line in f]


def read_jsonl(path):
    with open(path, encoding="utf-8") as f:
        return [json.loads(line) for line in f]


def noun(word, senses, translations=None, sounds=None, **extra):
    obj = {"word": word, "pos": "noun", "lang_code": "en", "senses": senses}
    if translations is not None:
        obj["translations"] = translations
    if sounds is not None:
        obj["sounds"] = sounds
    obj.update(extra)
    return obj


class GoldenOutputTest(unittest.TestCase):
    """The expected output is the contract with the Java import (backend#292)."""

    def test_sample_input_produces_expected_output(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = os.path.join(tmp, "out.jsonl.gz")
            run(os.path.join(FIXTURES, "sample-input.jsonl"), out, generated_at=GENERATED_AT)
            self.assertEqual(read_jsonl(os.path.join(FIXTURES, "expected-output.jsonl")), read_jsonl_gz(out))

    def test_gzip_input_is_supported(self):
        with tempfile.TemporaryDirectory() as tmp:
            gz_in = os.path.join(tmp, "sample-input.jsonl.gz")
            with open(os.path.join(FIXTURES, "sample-input.jsonl"), "rb") as src, gzip.open(gz_in, "wb") as dst:
                dst.write(src.read())
            out = os.path.join(tmp, "out.jsonl.gz")
            run(gz_in, out, generated_at=GENERATED_AT)
            expected = read_jsonl(os.path.join(FIXTURES, "expected-output.jsonl"))
            actual = read_jsonl_gz(out)
            self.assertEqual(expected[1:], actual[1:])
            self.assertEqual(expected[0]["_meta"]["source_sha256"], actual[0]["_meta"]["source_sha256"])

    def test_header_is_first_line(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = os.path.join(tmp, "out.jsonl.gz")
            run(os.path.join(FIXTURES, "sample-input.jsonl"), out, generated_at=GENERATED_AT)
            first = read_jsonl_gz(out)[0]
            self.assertEqual(1, first["_meta"]["format_version"])
            self.assertEqual(7, first["_meta"]["word_count"])


class BuildWordTest(unittest.TestCase):

    def test_counts_translations_of_all_languages_but_outputs_only_german(self):
        word = build_word("water", [noun("water", [{
            "glosses": ["A liquid."],
            "translations": [
                {"lang_code": "de", "word": "Wasser", "sense": "liquid", "tags": ["neuter"]},
                {"lang_code": "fr", "word": "eau", "sense": "liquid"},
                {"lang_code": "fr", "word": "flotte", "sense": "liquid"},
            ]}])])
        self.assertEqual(3, word["translation_count"])
        self.assertEqual(2, word["translation_lang_count"])
        self.assertEqual([{"word": "Wasser", "sense": "liquid", "tags": ["neuter"]}], word["entries"][0]["translations_de"])

    def test_old_translation_field_code_is_supported(self):
        word = build_word("water", [noun("water", [{"glosses": ["A liquid."]}],
                                         translations=[{"code": "de", "word": "Wasser", "sense": "liquid"}])])
        self.assertEqual("Wasser", word["entries"][0]["translations_de"][0]["word"])

    def test_same_part_of_speech_is_merged_into_one_entry(self):
        word = build_word("march", [
            noun("march", [{"glosses": ["A formal way of walking."]}], sounds=[{"ipa": "/mɑːtʃ/"}]),
            {"word": "march", "pos": "verb", "lang_code": "en", "senses": [{"glosses": ["To walk."]}]},
            noun("march", [{"glosses": ["A border region."]}], sounds=[{"ipa": "/other/"}]),
        ])
        self.assertEqual(["noun", "verb"], [e["pos"] for e in word["entries"]])
        self.assertEqual(["A formal way of walking.", "A border region."], [s["gloss"] for s in word["entries"][0]["senses"]])
        self.assertEqual("/mɑːtʃ/", word["entries"][0]["ipa"])

    def test_most_specific_gloss_of_a_subsense_is_used(self):
        word = build_word("run", [{"word": "run", "pos": "verb", "lang_code": "en",
                                   "senses": [{"glosses": ["To move swiftly.", "To go at a fast pace."]}]}])
        self.assertEqual("To go at a fast pace.", word["entries"][0]["senses"][0]["gloss"])

    def test_only_short_usage_examples_are_taken(self):
        word = build_word("hour", [noun("hour", [{"glosses": ["Time."], "examples": [
            {"type": "quotation", "text": "From childhood's hour I have not been"},
            {"text": "Holonyms: day < week"},
        ]}])])
        self.assertIsNone(word["entries"][0]["senses"][0]["example"])

    def test_form_of_senses_are_kept_but_not_counted(self):
        word = build_word("houses", [noun("houses", [{"glosses": ["plural of house"], "tags": ["form-of", "plural"]}],
                                          sounds=[{"ipa": "/ˈhaʊzɪz/"}])])
        self.assertEqual(0, word["sense_count"])
        self.assertFalse(word["suggestable"])
        self.assertIsNone(word["article"])
        self.assertEqual("plural of house", word["entries"][0]["senses"][0]["gloss"])

    def test_article_only_for_nouns(self):
        verb = build_word("eat", [{"word": "eat", "pos": "verb", "lang_code": "en", "sounds": [{"ipa": "/iːt/"}],
                                   "senses": [{"glosses": ["To consume."]}]}])
        self.assertIsNone(verb["article"])
        apple = build_word("apple", [noun("apple", [{"glosses": ["A fruit."]}], sounds=[{"ipa": "/ˈæp.əl/"}])])
        self.assertEqual("an", apple["article"])

    def test_suggestable_rules(self):
        def sugg(pos, tags=None):
            return build_word("w", [{"word": "w", "pos": pos, "lang_code": "en",
                                     "senses": [{"glosses": ["g"], "tags": tags or []}]}])["suggestable"]
        for pos in ("noun", "verb", "adj", "adv"):
            self.assertTrue(sugg(pos), pos)
        for pos in ("name", "phrase", "proverb", "prep"):
            self.assertFalse(sugg(pos), pos)
        for tag in ("obsolete", "archaic", "rare", "misspelling", "alt-of", "form-of"):
            self.assertFalse(sugg("noun", [tag]), tag)
        self.assertTrue(sugg("noun", ["countable", "informal"]))

    def test_abbreviations_are_not_suggestable(self):
        for tag in ("abbreviation", "initialism", "acronym"):
            word = build_word("ST", [noun("ST", [{"glosses": ["g"], "tags": [tag]}])])
            self.assertFalse(word["suggestable"], tag)

    def test_noun_without_ipa_uses_ipa_of_other_part_of_speech(self):
        word = build_word("European", [
            {"word": "European", "pos": "adj", "lang_code": "en", "sounds": [{"ipa": "/ˌjʊəɹəˈpiːən/"}],
             "senses": [{"glosses": ["Of Europe."]}]},
            noun("European", [{"glosses": ["A person from Europe."]}]),
        ])
        self.assertEqual("a", word["article"])

    def test_multi_word_noun_uses_article_of_first_word(self):
        lookup = {"railway": "a", "old": "an"}.get
        self.assertEqual("a", build_word("railway station", [noun("railway station", [{"glosses": ["g"]}])],
                                         article_lookup=lookup)["article"])
        self.assertEqual("an", build_word("old man", [noun("old man", [{"glosses": ["g"]}])], article_lookup=lookup)["article"])
        self.assertIsNone(build_word("unknown thing", [noun("unknown thing", [{"glosses": ["g"]}])],
                                     article_lookup=lookup)["article"])

    def test_own_ipa_wins_over_first_word_lookup(self):
        word = build_word("hour hand", [noun("hour hand", [{"glosses": ["g"]}], sounds=[{"ipa": "/ˈaʊə ˌhænd/"}])],
                          article_lookup={"hour": "a"}.get)
        self.assertEqual("an", word["article"])

    def test_word_without_glosses_is_dropped(self):
        self.assertIsNone(build_word("x", [noun("x", [{"tags": ["no-gloss"]}])]))

    def test_etymology_only_with_option(self):
        objs = [noun("house", [{"glosses": ["A building."]}], etymology_text="From Old English hūs."),
                noun("house", [{"glosses": ["House music."]}], etymology_text="Shortened from house music.")]
        self.assertIsNone(build_word("house", objs)["entries"][0]["etymology"])
        self.assertEqual("From Old English hūs.\n\nShortened from house music.",
                         build_word("house", objs, with_etymology=True)["entries"][0]["etymology"])

    def test_frequency_function_is_applied(self):
        word = build_word("house", [noun("house", [{"glosses": ["A building."]}])], frequency_fn=lambda w: 5.25)
        self.assertEqual(5.25, word["frequency"])


class TwoPassArticleTest(unittest.TestCase):

    def test_multi_word_noun_gets_article_from_first_word_anywhere_in_file(self):
        lines = [
            noun("apple tree", [{"glosses": ["A tree."]}]),
            {"word": "apple", "pos": "noun", "lang_code": "en", "sounds": [{"ipa": "/ˈæp.əl/"}], "senses": [{"glosses": ["A fruit."]}]},
        ]
        with tempfile.TemporaryDirectory() as tmp:
            src = os.path.join(tmp, "in.jsonl")
            with open(src, "w", encoding="utf-8") as f:
                f.write("\n".join(json.dumps(o, ensure_ascii=False) for o in lines) + "\n")
            out = os.path.join(tmp, "out.jsonl.gz")
            run(src, out)
            articles = {o["word"]: o["article"] for o in read_jsonl_gz(out)[1:]}
            self.assertEqual({"apple tree": "an", "apple": "an"}, articles)


class InputOrderTest(unittest.TestCase):

    def test_non_adjacent_lines_of_one_word_are_rejected(self):
        lines = [noun("a", [{"glosses": ["g"]}]), noun("b", [{"glosses": ["g"]}]), noun("a", [{"glosses": ["g"]}])]
        with tempfile.TemporaryDirectory() as tmp:
            src = os.path.join(tmp, "in.jsonl")
            with open(src, "w", encoding="utf-8") as f:
                f.write("\n".join(json.dumps(o) for o in lines) + "\n")
            with self.assertRaises(NonAdjacentWordError):
                run(src, os.path.join(tmp, "out.jsonl.gz"))


if __name__ == "__main__":
    unittest.main()
