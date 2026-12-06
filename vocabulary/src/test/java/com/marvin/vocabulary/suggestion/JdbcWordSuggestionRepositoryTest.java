package com.marvin.vocabulary.suggestion;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.vocabulary.dto.WordSuggestion;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class JdbcWordSuggestionRepositoryTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    private static DataSource dataSource;

    private JdbcWordSuggestionRepository repository;
    private long nextId;

    @BeforeAll
    static void migrate() throws SQLException {
        dataSource = DictionaryTestDatabase.migrate(POSTGRES);
    }

    @BeforeEach
    void setUp() throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("TRUNCATE dictionary.word CASCADE");
        }
        repository = new JdbcWordSuggestionRepository(dataSource);
        nextId = 1;
    }

    private long word(final String word, final boolean suggestable, final Double frequency, final int translations, final int senses) {
        final long id = nextId++;
        try (Connection connection = dataSource.getConnection();
                PreparedStatement ps = connection.prepareStatement("INSERT INTO dictionary.word (id, word, suggestable, frequency, translation_count, "
                        + "translation_lang_count, sense_count) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setLong(1, id);
            ps.setString(2, word);
            ps.setBoolean(3, suggestable);
            ps.setObject(4, frequency);
            ps.setInt(5, translations);
            ps.setInt(6, 0);
            ps.setInt(7, senses);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return id;
    }

    private void entry(final long wordId, final String pos) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement ps = connection.prepareStatement("INSERT INTO dictionary.word_entry (id, word_id, pos) VALUES (?, ?, ?)")) {
            ps.setLong(1, nextId++);
            ps.setLong(2, wordId);
            ps.setString(3, pos);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<String> words(final String prefix, final int limit) {
        return repository.findSuggestions(prefix, limit).stream().map(WordSuggestion::word).toList();
    }

    @Test
    void shouldOnlyReturnSuggestableWordsMatchingThePrefixCaseInsensitively() {
        word("house", true, 5.0, 10, 5);
        word("House", true, 3.0, 5, 3);
        word("housing", false, 4.0, 5, 3);
        word("horse", true, 5.5, 5, 3);
        word("shoe", true, 5.0, 5, 3);

        assertThat(words("HOU", 10)).containsExactlyInAnyOrder("house", "House");
    }

    @Test
    void shouldPutExactSpellingFirstButNotOtherCaseVariants() {
        word("ST", true, 4.0, 50, 9);
        word("st", true, null, 0, 1);
        word("stone", true, 5.0, 5, 3);

        assertThat(words("st", 10)).containsExactly("st", "stone", "ST");
        assertThat(words("ST", 10)).containsExactly("ST", "stone", "st");
    }

    @Test
    void shouldOrderByFrequencyThenTranslationCountThenSenseCountThenLengthThenWord() {
        word("hoax", true, null, 9, 9);
        word("honey", true, 5.0, 1, 1);
        word("hotel", true, 5.0, 8, 1);
        word("horse", true, 5.0, 8, 4);
        word("hosts", true, 5.0, 8, 4);
        word("hose", true, 5.0, 8, 4);
        word("home", true, 6.0, 0, 0);

        assertThat(words("ho", 10)).containsExactly("home", "hose", "horse", "hosts", "hotel", "honey", "hoax");
    }

    @Test
    void shouldRespectLimit() {
        word("hoa", true, 1.0, 1, 1);
        word("hob", true, 2.0, 1, 1);
        word("hoc", true, 3.0, 1, 1);

        assertThat(words("ho", 2)).containsExactly("hoc", "hob");
    }

    @Test
    void shouldCollectDistinctPartsOfSpeechInStableOrder() {
        final long house = word("house", true, 5.0, 1, 1);
        entry(house, "noun");
        entry(house, "verb");
        entry(house, "noun");
        entry(house, null);
        word("home", true, 4.0, 1, 1);

        final List<WordSuggestion> result = repository.findSuggestions("ho", 10);

        assertThat(result).containsExactly(new WordSuggestion("house", List.of("noun", "verb")), new WordSuggestion("home", List.of()));
    }

    @Test
    void shouldEscapeLikeWildcardsInPrefix() {
        word("ho_se", true, 1.0, 1, 1);
        word("house", true, 5.0, 1, 1);
        word("100%", true, 1.0, 1, 1);
        word("100 percent", true, 1.0, 1, 1);

        assertThat(words("ho_", 10)).containsExactly("ho_se");
        assertThat(words("100%", 10)).containsExactly("100%");
        assertThat(words("ho\\", 10)).isEmpty();
    }

    @Test
    void shouldMatchPrefixWithSpacesHyphensAndApostrophes() {
        word("ice cream", true, 1.0, 1, 1);
        word("ice-cold", true, 1.0, 1, 1);
        word("don't", true, 1.0, 1, 1);

        assertThat(words("ice c", 10)).containsExactly("ice cream");
        assertThat(words("ice-", 10)).containsExactly("ice-cold");
        assertThat(words("don'", 10)).containsExactly("don't");
    }

    @Test
    void shouldUseTheSuggestionIndexWithoutHeapAccessAfterVacuum() throws SQLException {
        for (int i = 0; i < 3000; i++) {
            word("ho" + i, true, (double) (i % 7), i % 5, i % 3);
            word("xx" + i, i % 2 == 0, null, 0, 0);
        }
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("VACUUM ANALYZE dictionary.word");
            statement.execute("SET enable_seqscan = off");
            statement.execute("SET enable_bitmapscan = off");
            final StringBuilder plan = new StringBuilder();
            try (PreparedStatement ps = connection.prepareStatement("EXPLAIN " + JdbcWordSuggestionRepository.SUGGESTION_SQL)) {
                ps.setString(1, "ho%");
                ps.setString(2, "ho");
                ps.setInt(3, 10);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        plan.append(rs.getString(1)).append('\n');
                    }
                }
            }
            assertThat(plan.toString()).contains("Index Only Scan using idx_dictionary_word_suggest");
        }
    }
}
