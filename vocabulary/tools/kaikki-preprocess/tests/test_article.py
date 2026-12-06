import unittest

from article import choose_ipa, resolve_article


class ResolveArticleTest(unittest.TestCase):

    def test_vowel_sound_gives_an(self):
        self.assertEqual("an", resolve_article("/aʊə/"))  # hour
        self.assertEqual("an", resolve_article("/ʌmˈbɹɛlə/"))  # umbrella
        self.assertEqual("an", resolve_article("/ˈæp.əl/"))  # apple
        self.assertEqual("an", resolve_article("/ˈɒnɪst/"))  # honest
        self.assertEqual("an", resolve_article("/ˈɛf.biː.aɪ/"))  # FBI

    def test_consonant_sound_gives_a(self):
        self.assertEqual("a", resolve_article("/haʊ̯s/"))  # house
        self.assertEqual("a", resolve_article("/junɪˈvɜːsəti/"))  # university
        self.assertEqual("a", resolve_article("/wʌn/"))  # one
        self.assertEqual("a", resolve_article("/ˌjʊəɹəˈpiːən/"))  # European
        self.assertEqual("a", resolve_article("/hɜːb/"))  # herb (UK)
        self.assertEqual("a", resolve_article("/mɑɹt͡ʃ/"))  # march

    def test_phonetic_brackets_are_supported(self):
        self.assertEqual("a", resolve_article("[haʊ̯s]"))

    def test_missing_or_ambiguous_ipa_gives_none(self):
        self.assertIsNone(resolve_article(None))
        self.assertIsNone(resolve_article(""))
        self.assertIsNone(resolve_article("/(h)ɪsˈtɒɹɪk/"))  # historic
        self.assertIsNone(resolve_article("/(h)ɝb/"))  # herb (US)
        self.assertIsNone(resolve_article("[-ɾi]"))  # fragment


class ChooseIpaTest(unittest.TestCase):

    def test_prefers_received_pronunciation(self):
        sounds = [
            {"ipa": "/mɑɹt͡ʃ/", "tags": ["US"]},
            {"ipa": "/mɑːtʃ/", "tags": ["Received-Pronunciation"]},
        ]
        self.assertEqual("/mɑːtʃ/", choose_ipa(sounds))

    def test_prefers_uk_over_us(self):
        sounds = [
            {"ipa": "/(h)ɝb/", "tags": ["Canada", "US"]},
            {"ipa": "/hɜːb/", "tags": ["Australia", "New-Zealand", "UK"]},
        ]
        self.assertEqual("/hɜːb/", choose_ipa(sounds))

    def test_prefers_phonemic_over_phonetic(self):
        sounds = [
            {"ipa": "[haʊ̯s]", "tags": ["Received-Pronunciation"]},
            {"ipa": "/haʊ̯s/", "tags": ["Received-Pronunciation"]},
        ]
        self.assertEqual("/haʊ̯s/", choose_ipa(sounds))

    def test_untagged_before_regional_variant(self):
        sounds = [
            {"ipa": "/ɹʊn/", "tags": ["Ireland"]},
            {"ipa": "/ɹʌn/"},
        ]
        self.assertEqual("/ɹʌn/", choose_ipa(sounds))

    def test_skips_fragments_and_entries_without_ipa(self):
        sounds = [
            {"audio": "x.ogg"},
            {"ipa": "[-ɾi]", "tags": ["General-American"]},
            {"ipa": "/junɪˈvɝsəti/", "tags": ["General-American"]},
        ]
        self.assertEqual("/junɪˈvɝsəti/", choose_ipa(sounds))

    def test_no_ipa_gives_none(self):
        self.assertIsNone(choose_ipa([]))
        self.assertIsNone(choose_ipa(None))
        self.assertIsNone(choose_ipa([{"audio": "x.ogg"}]))


if __name__ == "__main__":
    unittest.main()
