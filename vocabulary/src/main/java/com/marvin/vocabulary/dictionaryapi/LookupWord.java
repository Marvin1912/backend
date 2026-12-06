package com.marvin.vocabulary.dictionaryapi;

import java.util.List;

/**
 * A word with all its entries as stored in the local dictionary.
 *
 * @param word    the spelling as in kaikki
 * @param article the indefinite article ({@code a}/{@code an}), may be null
 * @param entries the entries in stored order
 */
record LookupWord(String word, String article, List<LookupEntry> entries) {

}
