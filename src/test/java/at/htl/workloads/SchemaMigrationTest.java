package at.htl.workloads;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the Flyway schema (V1__init_schema.sql) directly via JDBC: constraints, delete rules
 * and indexes that Hibernate's {@code validate} does not look at. Every test runs in its own
 * transaction and rolls back, so the demo data stays intact for the other tests.
 */
@QuarkusTest
class SchemaMigrationTest {

    private static final String CHECK_VIOLATION = "23514";
    private static final String RESTRICT_VIOLATION = "23001";
    private static final String UNIQUE_VIOLATION = "23505";

    @Inject
    DataSource dataSource;

    private Connection connection;

    @BeforeEach
    void openTransaction() throws SQLException {
        connection = dataSource.getConnection();
        connection.setAutoCommit(false);
    }

    @AfterEach
    void rollback() throws SQLException {
        connection.rollback();
        connection.close();
    }

    @Test
    void flywayAppliedBaseSchemaAndDemoData() throws SQLException {
        assertEquals(1, count("select count(*) from soundvault.flyway_schema_history "
                + "where version = '1' and success"));
        assertEquals(1, count("select count(*) from soundvault.flyway_schema_history "
                + "where description = 'demo data' and success"));
        assertTrue(count("select count(*) from soundvault.audio_item") > 0);
    }

    @Test
    void searchAndJoinColumnsAreIndexed() throws SQLException {
        var indexes = new HashSet<String>();
        try (var rs = connection.createStatement().executeQuery(
                "select indexname from pg_indexes where schemaname = 'soundvault'")) {
            while (rs.next()) {
                indexes.add(rs.getString(1));
            }
        }
        assertTrue(indexes.containsAll(Set.of(
                "ix_audio_item_title",
                "ix_artist_name",
                "ix_listening_session_started_at",
                "pk_playlist_entry",
                "ix_playlist_entry_audio_item")), indexes::toString);
    }

    @Test
    void playlistEntryPositionMustStartAtOne() {
        assertSqlState(CHECK_VIOLATION, "insert into soundvault.playlist_entry "
                + "(playlist_id, position, audio_item_id, added_at) values (3, 0, 1, now())");
    }

    @Test
    void playlistEntryKeyIsUniquePerPlaylistAndPosition() {
        assertSqlState(UNIQUE_VIOLATION, "insert into soundvault.playlist_entry "
                + "(playlist_id, position, audio_item_id, added_at) values (1, 1, 2, now())");
    }

    @Test
    void usernameIsUnique() {
        assertSqlState(UNIQUE_VIOLATION, "insert into soundvault.app_user (username, created_at) "
                + "values ('elena', now())");
    }

    @Test
    void deletingPlaylistCascadesToEntries() throws SQLException {
        execute("delete from soundvault.playlist where id = 1");
        assertEquals(0, count("select count(*) from soundvault.playlist_entry where playlist_id = 1"));
    }

    @Test
    void deletingAudioItemRemovesSubclassRowAndGenreLinks() throws SQLException {
        // item 7 is a track that is not used in sessions, playlists or favorites
        execute("delete from soundvault.audio_item where id = 7");
        assertEquals(0, count("select count(*) from soundvault.track where id = 7"));
        assertEquals(0, count("select count(*) from soundvault.audio_item_genre where audio_item_id = 7"));
    }

    @Test
    void audioItemInUseCannotBeDeleted() {
        // item 3 is used in playlist 1 and a listening session (ON DELETE RESTRICT)
        assertSqlState(RESTRICT_VIOLATION, "delete from soundvault.audio_item where id = 3");
    }

    private void assertSqlState(String expected, String sql) {
        var ex = assertThrows(SQLException.class, () -> execute(sql));
        assertEquals(expected, ex.getSQLState(), ex.getMessage());
    }

    private void execute(String sql) throws SQLException {
        try (var st = connection.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    private long count(String sql) throws SQLException {
        try (var rs = connection.createStatement().executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
