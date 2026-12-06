package com.marvin.vocabulary.dictionaryimport;

import java.io.IOException;
import java.io.StringReader;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.List;
import javax.sql.DataSource;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyManager;
import org.springframework.stereotype.Repository;

/**
 * Loads the dictionary with PostgreSQL {@code COPY} inside a single transaction.
 */
@Repository
public class JdbcDictionaryImportStore implements DictionaryImportStore {

    static final List<String> INDEX_STATEMENTS = List.of(
            "CREATE INDEX IF NOT EXISTS idx_dictionary_word_lower ON dictionary.word (lower(word) text_pattern_ops)",
            "CREATE INDEX IF NOT EXISTS idx_dictionary_word_entry_word_id ON dictionary.word_entry (word_id)",
            "CREATE INDEX IF NOT EXISTS idx_dictionary_word_sense_entry_id ON dictionary.word_sense (entry_id)",
            "CREATE INDEX IF NOT EXISTS idx_dictionary_word_translation_entry_id ON dictionary.word_translation (entry_id)");

    static final List<String> ANALYZE_STATEMENTS = List.of(
            "ANALYZE dictionary.word", "ANALYZE dictionary.word_entry", "ANALYZE dictionary.word_sense",
            "ANALYZE dictionary.word_translation");

    private static final String COPY_WORD = "COPY dictionary.word (id, word, article, suggestable, translation_count, translation_lang_count, "
            + "sense_count, frequency) FROM STDIN";
    private static final String COPY_ENTRY = "COPY dictionary.word_entry (id, word_id, pos, ipa, etymology) FROM STDIN";
    private static final String COPY_SENSE = "COPY dictionary.word_sense (id, entry_id, gloss, example, tags) FROM STDIN";
    private static final String COPY_TRANSLATION = "COPY dictionary.word_translation (id, entry_id, german_word, sense_hint, tags) FROM STDIN";

    private static final String TRUNCATE = "TRUNCATE dictionary.word, dictionary.import_info CASCADE";
    private static final String INSERT_INFO = "INSERT INTO dictionary.import_info (id, format_version, source_sha256, generated_at, imported_at, "
            + "word_count) VALUES (1, ?, ?, ?, now(), ?)";

    private final DataSource dataSource;

    public JdbcDictionaryImportStore(final DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public boolean hasData() {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery("SELECT EXISTS (SELECT 1 FROM dictionary.word)")) {
            return rs.next() && rs.getBoolean(1);
        } catch (SQLException e) {
            throw new DictionaryImportException("Pruefung auf vorhandene Woerterbuchdaten fehlgeschlagen: " + e.getMessage(), e);
        }
    }

    @Override
    public DictionaryImportSession begin(final boolean truncateFirst) {
        Connection connection = null;
        try {
            connection = dataSource.getConnection();
            connection.setAutoCommit(false);
            if (truncateFirst) {
                try (Statement statement = connection.createStatement()) {
                    statement.execute(TRUNCATE);
                }
            }
            return new JdbcSession(connection);
        } catch (SQLException e) {
            closeQuietly(connection);
            throw new DictionaryImportException("Import konnte nicht gestartet werden: " + e.getMessage(), e);
        }
    }

    private static void closeQuietly(final Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.rollback();
            connection.close();
        } catch (SQLException ignored) {
            // nothing more to do, the connection is unusable anyway
        }
    }

    private static final class JdbcSession implements DictionaryImportSession {

        private final Connection connection;
        private boolean committed;

        private JdbcSession(final Connection connection) {
            this.connection = connection;
        }

        @Override
        public void writeBatch(final CopyBatch batch) {
            try {
                final CopyManager copy = connection.unwrap(PGConnection.class).getCopyAPI();
                copyIfPresent(copy, COPY_WORD, batch.words());
                copyIfPresent(copy, COPY_ENTRY, batch.entries());
                copyIfPresent(copy, COPY_SENSE, batch.senses());
                copyIfPresent(copy, COPY_TRANSLATION, batch.translations());
            } catch (SQLException | IOException e) {
                throw new DictionaryImportException("COPY fehlgeschlagen: " + e.getMessage(), e);
            }
        }

        private static void copyIfPresent(final CopyManager copy, final String sql, final String rows) throws SQLException, IOException {
            if (!rows.isEmpty()) {
                copy.copyIn(sql, new StringReader(rows));
            }
        }

        @Override
        public void commit(final DictionaryFileMeta meta, final long wordCount) {
            try {
                try (Statement statement = connection.createStatement()) {
                    for (final String sql : INDEX_STATEMENTS) {
                        statement.execute(sql);
                    }
                }
                insertInfo(meta, wordCount);
                try (Statement statement = connection.createStatement()) {
                    for (final String sql : ANALYZE_STATEMENTS) {
                        statement.execute(sql);
                    }
                }
                connection.commit();
                committed = true;
            } catch (SQLException e) {
                throw new DictionaryImportException("Abschluss des Imports fehlgeschlagen: " + e.getMessage(), e);
            }
        }

        private void insertInfo(final DictionaryFileMeta meta, final long wordCount) throws SQLException {
            try (PreparedStatement ps = connection.prepareStatement(INSERT_INFO)) {
                ps.setInt(1, meta.formatVersion());
                ps.setString(2, meta.sourceSha256());
                ps.setTimestamp(3, meta.generatedAt() == null ? null : Timestamp.from(meta.generatedAt()));
                ps.setLong(4, wordCount);
                ps.executeUpdate();
            }
        }

        @Override
        public void close() {
            try {
                if (!committed) {
                    connection.rollback();
                }
                connection.setAutoCommit(true);
                connection.close();
            } catch (SQLException e) {
                throw new DictionaryImportException("Verbindung konnte nicht sauber geschlossen werden: " + e.getMessage(), e);
            }
        }
    }
}
