"""Choice of the preferred IPA variant and derivation of the indefinite article (a/an).

The article depends on the first sound of a word, not on its first letter
("an hour", "a university"). It is therefore derived from the IPA transcription.
"""

import unicodedata

# Lower rank wins. Tags are kaikki/wiktextract sound tags.
_TAG_RANKS = (
    ({"Received-Pronunciation"}, 0),
    ({"UK", "British"}, 1),
    ({"General-American"}, 2),
    ({"US"}, 3),
)
_UNTAGGED_RANK = 4
_OTHER_RANK = 5

_VOWELS = set("aeiouyæɑɒɔəɛɜɝɚɪʊʌɐøœɘɵɞɤɯɨʉ")
_IGNORED_LEADING = set("ˈˌ.‿ ")


def _strip_brackets(ipa):
    ipa = ipa.strip()
    if len(ipa) >= 2 and ipa[0] in "/[" and ipa[-1] in "/]":
        return ipa[1:-1].strip()
    return ipa


def _rank(sound):
    tags = set(sound.get("tags") or [])
    if not tags:
        return _UNTAGGED_RANK
    for wanted, rank in _TAG_RANKS:
        if tags & wanted:
            return rank
    return _OTHER_RANK


def choose_ipa(sounds):
    """Returns the preferred IPA transcription from a kaikki ``sounds`` list, or None.

    Preference: Received Pronunciation, UK/British, General American, US, untagged, other.
    Within the same rank a phonemic transcription (/.../) beats a phonetic one ([...]).
    Fragments such as "[-ɾi]" are ignored.
    """
    best = None
    for index, sound in enumerate(sounds or []):
        ipa = (sound.get("ipa") or "").strip()
        if not ipa or _strip_brackets(ipa).startswith("-"):
            continue
        key = (_rank(sound), 0 if ipa.startswith("/") else 1, index)
        if best is None or key < best[0]:
            best = (key, ipa)
    return best[1] if best else None


def resolve_article(ipa):
    """Returns "a" or "an" for the given IPA transcription, or None if it cannot be decided."""
    if not ipa:
        return None
    body = _strip_brackets(ipa)
    for char in body:
        if char in _IGNORED_LEADING or unicodedata.category(char) == "Mn":
            continue
        if char in "(-":
            # optional sound such as "(h)" or a fragment: not decidable
            return None
        if char in _VOWELS:
            return "an"
        if char.isalpha():
            return "a"
        return None
    return None
