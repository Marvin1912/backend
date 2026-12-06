package com.marvin.vocabulary.dictionaryapi;

import com.marvin.vocabulary.exceptions.DictionaryApiException;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.stereotype.Repository;

/**
 * Reads words, entries and senses from the local kaikki dictionary (schema {@code dictionary}).
 *
 * <p>All access is blocking JDBC and must be scheduled on a blocking-capable scheduler by the caller.
 */
@Repository
public class DictionaryRepository {

    private static final String SELECT_WORDS = "SELECT id, word, article FROM dictionary.word WHERE lower(word) = lower(?) "
            + "ORDER BY (word = ?) DESC, id";
    private static final String SELECT_ENTRIES = "SELECT id, word_id, pos, ipa FROM dictionary.word_entry WHERE word_id = ANY(?) ORDER BY id";
    private static final String SELECT_SENSES = "SELECT entry_id, gloss, example FROM dictionary.word_sense WHERE entry_id = ANY(?) ORDER BY id";

    private static final String SELECT_TRANSLATIONS = "SELECT entry_id, german_word, sense_hint, tags FROM dictionary.word_translation "
            + "WHERE entry_id = ANY(?) ORDER BY id";

    private final DataSource dataSource;

    public DictionaryRepository(final DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Finds all words matching the term, the exact spelling first, then other capitalizations.
     *
     * @param term the lookup term
     * @return the matching words with entries and senses, empty if none
     */
    public List<LookupWord> findByTerm(final String term) {
        try (Connection connection = dataSource.getConnection()) {
            final Map<Long, String[]> words = loadWords(connection, term);
            if (words.isEmpty()) {
                return List.of();
            }
            final Map<Long, List<Object[]>> entriesByWord = new LinkedHashMap<>();
            final Map<Long, List<LookupSense>> sensesByEntry = new LinkedHashMap<>();
            final Map<Long, List<LookupTranslation>> translationsByEntry = new LinkedHashMap<>();
            loadEntries(connection, connection.createArrayOf("bigint", words.keySet().toArray()), entriesByWord);
            final List<Object> entryIds = new ArrayList<>();
            entriesByWord.values().forEach(list -> list.forEach(row -> entryIds.add(row[0])));
            if (!entryIds.isEmpty()) {
                final Array entryIdArray = connection.createArrayOf("bigint", entryIds.toArray());
                loadSenses(connection, entryIdArray, sensesByEntry);
                loadTranslations(connection, entryIdArray, translationsByEntry);
            }
            return assemble(words, entriesByWord, sensesByEntry, translationsByEntry);
        } catch (SQLException e) {
            throw new DictionaryApiException("Woerterbuch-Abfrage fehlgeschlagen: " + e.getMessage(), e, 500, "DICTIONARY_DB_ERROR");
        }
    }

    private static Map<Long, String[]> loadWords(final Connection connection, final String term) throws SQLException {
        final Map<Long, String[]> words = new LinkedHashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT_WORDS)) {
            ps.setString(1, term);
            ps.setString(2, term);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    words.put(rs.getLong(1), new String[] {rs.getString(2), rs.getString(3)});
                }
            }
        }
        return words;
    }

    private static void loadEntries(final Connection connection, final Array wordIds, final Map<Long, List<Object[]>> target)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_ENTRIES)) {
            ps.setArray(1, wordIds);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    target.computeIfAbsent(rs.getLong(2), k -> new ArrayList<>())
                            .add(new Object[] {rs.getLong(1), rs.getString(3), rs.getString(4)});
                }
            }
        }
    }

    private static void loadSenses(final Connection connection, final Array entryIds, final Map<Long, List<LookupSense>> target)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_SENSES)) {
            ps.setArray(1, entryIds);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    target.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new LookupSense(rs.getString(2), rs.getString(3)));
                }
            }
        }
    }

    private static void loadTranslations(final Connection connection, final Array entryIds,
            final Map<Long, List<LookupTranslation>> target) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_TRANSLATIONS)) {
            ps.setArray(1, entryIds);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    target.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                            .add(new LookupTranslation(rs.getString(2), rs.getString(3), readTags(rs.getArray(4))));
                }
            }
        }
    }

    private static List<String> readTags(final Array tags) throws SQLException {
        if (tags == null) {
            return List.of();
        }
        return List.of((String[]) tags.getArray());
    }

    private static List<LookupWord> assemble(final Map<Long, String[]> words, final Map<Long, List<Object[]>> entriesByWord,
            final Map<Long, List<LookupSense>> sensesByEntry, final Map<Long, List<LookupTranslation>> translationsByEntry) {
        final List<LookupWord> result = new ArrayList<>();
        words.forEach((id, data) -> {
            final List<LookupEntry> entries = new ArrayList<>();
            for (final Object[] row : entriesByWord.getOrDefault(id, List.of())) {
                final Long entryId = (Long) row[0];
                entries.add(new LookupEntry((String) row[1], (String) row[2], sensesByEntry.getOrDefault(entryId, List.of()),
                        translationsByEntry.getOrDefault(entryId, List.of())));
            }
            result.add(new LookupWord(data[0], data[1], entries));
        });
        return result;
    }
}
