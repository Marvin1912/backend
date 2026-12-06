package com.marvin.vocabulary.suggestion;

import com.marvin.vocabulary.dto.WordSuggestion;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.stereotype.Repository;

/**
 * Suggestion query on {@code dictionary.word}, served by the partial index {@code idx_dictionary_word_suggest} as index-only scan.
 */
@Repository
public class JdbcWordSuggestionRepository implements WordSuggestionRepository {

    static final String SUGGESTION_SQL = "SELECT id, word FROM dictionary.word WHERE suggestable AND lower(word) LIKE ? ESCAPE '\\' "
            + "ORDER BY (word = ?) DESC, frequency DESC NULLS LAST, " + SuggestionRankingCount.ACTIVE.column() + " DESC, sense_count DESC, "
            + "length(word), word LIMIT ?";

    private static final String POS_SQL = "SELECT word_id, pos FROM dictionary.word_entry WHERE word_id = ANY (?) AND pos IS NOT NULL "
            + "ORDER BY word_id, id";

    private final DataSource dataSource;

    public JdbcWordSuggestionRepository(final DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<WordSuggestion> findSuggestions(final String prefix, final int limit) {
        try (Connection connection = dataSource.getConnection()) {
            final Map<Long, String> words = findWords(connection, prefix, limit);
            if (words.isEmpty()) {
                return List.of();
            }
            final Map<Long, List<String>> partsOfSpeech = findPartsOfSpeech(connection, words.keySet().toArray(new Long[0]));
            final List<WordSuggestion> result = new ArrayList<>(words.size());
            words.forEach((id, word) -> result.add(new WordSuggestion(word, partsOfSpeech.getOrDefault(id, List.of()))));
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Suchvorschlaege konnten nicht gelesen werden: " + e.getMessage(), e);
        }
    }

    private static Map<Long, String> findWords(final Connection connection, final String prefix, final int limit) throws SQLException {
        final Map<Long, String> words = new LinkedHashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(SUGGESTION_SQL)) {
            ps.setString(1, escapeLike(prefix.toLowerCase(Locale.ROOT)) + "%");
            ps.setString(2, prefix);
            ps.setInt(3, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    words.put(rs.getLong(1), rs.getString(2));
                }
            }
        }
        return words;
    }

    private static Map<Long, List<String>> findPartsOfSpeech(final Connection connection, final Long[] ids) throws SQLException {
        final Map<Long, List<String>> result = new LinkedHashMap<>();
        final Array idArray = connection.createArrayOf("bigint", ids);
        try (PreparedStatement ps = connection.prepareStatement(POS_SQL)) {
            ps.setArray(1, idArray);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    final List<String> list = result.computeIfAbsent(rs.getLong(1), key -> new ArrayList<>());
                    final String pos = rs.getString(2);
                    if (!list.contains(pos)) {
                        list.add(pos);
                    }
                }
            }
        } finally {
            idArray.free();
        }
        return result;
    }

    static String escapeLike(final String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
