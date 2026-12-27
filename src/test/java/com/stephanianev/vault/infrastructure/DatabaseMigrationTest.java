package com.stephanianev.vault.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Runs the real Flyway migrations (V1 and V2) on an empty in-memory H2 database and
 * checks that the database itself enforces the rules they define.
 *
 * <p>Each test gets its own fresh database, so no test depends on another.
 *
 * <p>Rejections are checked by their standard SQLSTATE code, not just "some error",
 * so a test only passes when the intended rule is the one that fired.
 */
class DatabaseMigrationTest {

    private static final String DATABASE_USER = "sa";
    private static final String DATABASE_PASSWORD = "";

    /** The folders the app uses with H2 (spring.flyway.locations in application.properties). */
    private static final String[] H2_MIGRATION_FOLDERS = {
        "classpath:db/migration/common", "classpath:db/migration/h2"
    };

    /** Number of migration scripts in the folders above. */
    private static final int MIGRATION_SCRIPT_COUNT = 2;

    // Standard SQLSTATE codes for broken integrity rules.
    private static final String NOT_NULL_VIOLATION = "23502";
    private static final String FOREIGN_KEY_VIOLATION = "23503";
    private static final String UNIQUE_VIOLATION = "23505";
    private static final String CHECK_VIOLATION = "23513";

    private static final long WORK_CATEGORY_ID = 2;

    /** Stands in for real AES-GCM ciphertext; the database only sees bytes anyway. */
    private static final String FAKE_CIPHERTEXT = "X'0102030405'";

    private MigrateResult migrateResult;
    private Connection connection;

    @BeforeEach
    void migrateEmptyDatabase() throws SQLException {
        // A random name gives every test a new, empty database.
        // DB_CLOSE_DELAY=-1 keeps the database alive after Flyway closes its own
        // connection; without it H2 would delete the tables as soon as Flyway is done.
        String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";

        Flyway flyway = Flyway.configure()
                .dataSource(url, DATABASE_USER, DATABASE_PASSWORD)
                .locations(H2_MIGRATION_FOLDERS)
                .load();
        migrateResult = flyway.migrate();

        connection = DriverManager.getConnection(url, DATABASE_USER, DATABASE_PASSWORD);
    }

    @AfterEach
    void dropDatabase() throws SQLException {
        // Because of DB_CLOSE_DELAY=-1 the database would stay in memory until the
        // JVM exits, so it is shut down explicitly.
        execute("SHUTDOWN");
        connection.close();
    }

    // CF1
    @Test
    void migrationsRunOnEmptyDatabaseAndCreateAllFiveTables() throws SQLException {
        List<String> tableNames = queryStrings("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'PUBLIC' AND table_name <> 'flyway_schema_history'
                ORDER BY table_name
                """);

        assertTrue(migrateResult.success);
        assertEquals(MIGRATION_SCRIPT_COUNT, migrateResult.migrationsExecuted);
        assertEquals(
                List.of("AUDIT_CHECK_COUNT", "AUDIT_RUN", "CATEGORY", "ENTRY", "VAULT_META"),
                tableNames);
    }

    // Every existing vault file stores these checksums, and Flyway refuses to open a vault whose
    // scripts no longer match them. If this test fails, a script was edited: undo the edit and
    // add a new migration instead. Never change the numbers here.
    @Test
    void scriptsStillMatchTheChecksumsStoredInExistingVaults() throws SQLException {
        List<String> checksums = queryStrings("""
                SELECT "version" || ' ' || "checksum"
                FROM "flyway_schema_history" WHERE "type" = 'SQL' ORDER BY "installed_rank"
                """);

        assertEquals(List.of("1 -1043617477", "2 -342910206"), checksums);
    }

    // CF2
    @Test
    void seededCategoriesHaveFixedIdsNamesAndMaxAges() throws SQLException {
        List<String> categories = queryStrings("""
                SELECT id || ' ' || name || ' ' || max_password_age_days
                FROM category ORDER BY id
                """);

        assertEquals(List.of("1 General 365", "2 Work 180", "3 Finance 90"), categories);
    }

    // CF2
    @Test
    void firstNewCategoryGetsIdFour() throws SQLException {
        execute("INSERT INTO category (name, max_password_age_days) VALUES ('Social', 30)");

        List<String> ids = queryStrings("SELECT id FROM category WHERE name = 'Social'");

        assertEquals(List.of("4"), ids);
    }

    // CF3 (D1). Id 2 is used on purpose: a second row with id 1 would already be
    // rejected by the primary key, so only id 2 proves that CHECK (id = 1) exists.
    @Test
    void secondVaultMetaRowIsRejected() throws SQLException {
        insertVaultMeta(1);

        SQLException error = assertThrows(SQLException.class, () -> insertVaultMeta(2));

        assertEquals(CHECK_VIOLATION, error.getSQLState());
    }

    // CF3 (D5)
    @Test
    void deletingCategoryThatStillHasEntriesIsRejected() throws SQLException {
        insertEntry(WORK_CATEGORY_ID);

        SQLException error = assertThrows(SQLException.class,
                () -> execute("DELETE FROM category WHERE id = " + WORK_CATEGORY_ID));

        assertEquals(FOREIGN_KEY_VIOLATION, error.getSQLState());
    }

    // CF3 (database.md 4.3). Empty fields are encrypted too, so a NULL is never valid.
    @ParameterizedTest
    @ValueSource(strings = {"title_enc", "url_enc", "username_enc", "password_enc", "notes_enc"})
    void nullInEncryptedColumnIsRejected(String encryptedColumn) throws SQLException {
        insertEntry(WORK_CATEGORY_ID);

        SQLException error = assertThrows(SQLException.class,
                () -> execute("UPDATE entry SET " + encryptedColumn + " = NULL"));

        assertEquals(NOT_NULL_VIOLATION, error.getSQLState());
    }

    // CF3 (D4)
    @Test
    void secondCountForSameCheckInOneRunIsRejected() throws SQLException {
        long runId = insertAuditRun();
        insertCheckCount(runId, "WEAK_PASSWORD");

        SQLException error = assertThrows(SQLException.class,
                () -> insertCheckCount(runId, "WEAK_PASSWORD"));

        assertEquals(UNIQUE_VIOLATION, error.getSQLState());
    }

    // CF3 (database.md 4.2). An age of 0 would make every entry in the category "old".
    @Test
    void categoryWithMaxAgeBelowOneDayIsRejected() {
        SQLException error = assertThrows(SQLException.class, () -> execute(
                "INSERT INTO category (name, max_password_age_days) VALUES ('Social', 0)"));

        assertEquals(CHECK_VIOLATION, error.getSQLState());
    }

    // CF3, the boundary: exactly 1 day is the smallest allowed age.
    @Test
    void categoryWithMaxAgeOfOneDayIsAccepted() throws SQLException {
        execute("INSERT INTO category (name, max_password_age_days) VALUES ('Social', 1)");

        List<String> ages = queryStrings(
                "SELECT max_password_age_days FROM category WHERE name = 'Social'");

        assertEquals(List.of("1"), ages);
    }

    // CF4 (D5)
    @Test
    void deletingAuditRunAlsoDeletesItsCheckCounts() throws SQLException {
        long runId = insertAuditRun();
        insertCheckCount(runId, "WEAK_PASSWORD");
        insertCheckCount(runId, "REUSED_PASSWORD");

        execute("DELETE FROM audit_run WHERE id = " + runId);

        List<String> remainingCounts = queryStrings("SELECT COUNT(*) FROM audit_check_count");
        assertEquals(List.of("0"), remainingCounts);
    }

    // ---------- Helpers ----------

    private void insertVaultMeta(int id) throws SQLException {
        execute("""
                INSERT INTO vault_meta
                    (id, kdf_algorithm, kdf_iterations, kdf_salt, wrapped_dek, schema_version)
                VALUES (%d, 'PBKDF2WithHmacSHA256', 600000, %s, %s, 1)
                """.formatted(id, FAKE_CIPHERTEXT, FAKE_CIPHERTEXT));
    }

    private void insertEntry(long categoryId) throws SQLException {
        execute("""
                INSERT INTO entry
                    (id, category_id, title_enc, url_enc, username_enc, password_enc, notes_enc,
                     created_at, updated_at, password_changed_at)
                VALUES (RANDOM_UUID(), %d, %s, %s, %s, %s, %s,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """.formatted(categoryId, FAKE_CIPHERTEXT, FAKE_CIPHERTEXT, FAKE_CIPHERTEXT,
                FAKE_CIPHERTEXT, FAKE_CIPHERTEXT));
    }

    /** Saves an audit run and returns the id the database gave it. */
    private long insertAuditRun() throws SQLException {
        String sql = "INSERT INTO audit_run (run_at, score, entry_count) "
                + "VALUES (CURRENT_TIMESTAMP, 80, 5)";
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql, Statement.RETURN_GENERATED_KEYS);
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                generatedKeys.next();
                return generatedKeys.getLong(1);
            }
        }
    }

    private void insertCheckCount(long runId, String checkType) throws SQLException {
        execute("""
                INSERT INTO audit_check_count (run_id, check_type, finding_count)
                VALUES (%d, '%s', 1)
                """.formatted(runId, checkType));
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    /** Runs a query and returns the first column of every row as text. */
    private List<String> queryStrings(String sql) throws SQLException {
        List<String> values = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                values.add(resultSet.getString(1));
            }
        }
        return values;
    }
}
