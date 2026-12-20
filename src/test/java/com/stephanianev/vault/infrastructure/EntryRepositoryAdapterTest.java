package com.stephanianev.vault.infrastructure;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Checks that entries are stored unchanged (CF2), only as ciphertext (CF3), and that a
 * field moved to another place is rejected (CF4).
 *
 * <p>The tests run without a test transaction ({@code NOT_SUPPORTED}), like the console
 * app, which has no database session open between calls. Inside a transaction, a missing
 * {@code @EntityGraph} would go unnoticed, because the category could still be loaded
 * later. Nothing is rolled back, so each test starts by deleting all entries.
 */
@DataJpaTest(showSql = false)
@Import({EntryRepositoryAdapter.class, EntryMapper.class, AesGcmCryptoService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class EntryRepositoryAdapterTest {

    private static final Category GENERAL = new Category(Category.GENERAL_ID, "General", 365);
    private static final Category WORK = new Category(2, "Work", 180);

    private static final int AES_KEY_LENGTH_BITS = 256;

    // Microsecond precision, because the columns are TIMESTAMP(6).
    private static final Instant CREATED = Instant.parse("2026-03-01T10:15:30.123456Z");
    private static final Instant EDITED = Instant.parse("2026-04-02T11:16:31.654321Z");

    @Autowired
    private EntryRepositoryAdapter repository;

    @Autowired
    private JdbcTemplate jdbc;

    private SecretKey key;

    @BeforeEach
    void startWithNoEntries() throws NoSuchAlgorithmException {
        jdbc.update("DELETE FROM entry");

        KeyGenerator generator = KeyGenerator.getInstance("AES");
        generator.init(AES_KEY_LENGTH_BITS);
        key = generator.generateKey();
    }

    // CF2

    @Test
    void addedEntryIsFoundUnchanged() {
        VaultEntry entry = newEntry("Mail", "s3cret-Pässword", WORK);

        repository.add(entry, key);

        assertEquals(entry, repository.findById(entry.id(), key).orElseThrow());
    }

    @Test
    void findAllReturnsEveryEntryUnchanged() {
        VaultEntry mail = newEntry("Mail", "first-password", GENERAL);
        VaultEntry bank = newEntry("Bank", "second-password", WORK);
        repository.add(mail, key);
        repository.add(bank, key);

        // Compared as a set, because findAll promises no order.
        assertEquals(Set.of(mail, bank), Set.copyOf(repository.findAll(key)));
    }

    @Test
    void updateReplacesTheStoredEntryWithoutAddingARow() {
        VaultEntry original = newEntry("Mail", "old-password", GENERAL);
        repository.add(original, key);

        EntryDetails newDetails = new EntryDetails(
                "Mail (work)", "https://mail.example", "bob", "new-password", "moved", WORK);
        VaultEntry edited = original.edit(newDetails, EDITED);
        repository.update(edited, key);

        assertEquals(edited, repository.findById(original.id(), key).orElseThrow());
        assertEquals(1, countEntryRows());
    }

    @Test
    void deletedEntryIsGone() {
        VaultEntry entry = newEntry("Mail", "password-1", GENERAL);
        repository.add(entry, key);

        repository.deleteById(entry.id());

        assertTrue(repository.findById(entry.id(), key).isEmpty());
        assertEquals(0, countEntryRows());
    }

    // CF3

    @Test
    void storedRowHoldsOnlyCiphertext() {
        // Every field is non-empty and distinct, so finding its bytes in a column would
        // mean it was stored in plain text. "ä" (2 bytes in UTF-8) checks that lengths count bytes.
        EntryDetails details = new EntryDetails("Title-Bank", "https://bank.example",
                "user-alice", "Pässword-123", "note-pin-4711", GENERAL);
        VaultEntry entry = new VaultEntry(UUID.randomUUID(), details, CREATED, CREATED, CREATED);
        repository.add(entry, key);

        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM entry WHERE id = ?", entry.id());

        assertCiphertextOf(details.title(), row.get("TITLE_ENC"));
        assertCiphertextOf(details.url(), row.get("URL_ENC"));
        assertCiphertextOf(details.username(), row.get("USERNAME_ENC"));
        assertCiphertextOf(details.password(), row.get("PASSWORD_ENC"));
        assertCiphertextOf(details.notes(), row.get("NOTES_ENC"));
    }

    // CF4

    @Test
    void passwordsSwappedBetweenEntriesAreRejected() {
        VaultEntry first = newEntry("Mail", "first-password", GENERAL);
        VaultEntry second = newEntry("Bank", "second-password", GENERAL);
        repository.add(first, key);
        repository.add(second, key);

        byte[] firstPassword = readColumn("password_enc", first.id());
        byte[] secondPassword = readColumn("password_enc", second.id());
        writeColumn("password_enc", first.id(), secondPassword);
        writeColumn("password_enc", second.id(), firstPassword);

        assertThrows(TamperedDataException.class, () -> repository.findById(first.id(), key));
        // One damaged entry fails the whole list; it is never skipped.
        assertThrows(TamperedDataException.class, () -> repository.findAll(key));
    }

    @Test
    void fieldMovedToAnotherColumnIsRejected() {
        VaultEntry entry = newEntry("Mail", "the-password", GENERAL);
        repository.add(entry, key);

        writeColumn("password_enc", entry.id(), readColumn("username_enc", entry.id()));

        assertThrows(TamperedDataException.class, () -> repository.findById(entry.id(), key));
    }

    private VaultEntry newEntry(String title, String password, Category category) {
        EntryDetails details = new EntryDetails(title, "", "alice", password, "", category);
        return new VaultEntry(UUID.randomUUID(), details, CREATED, CREATED, CREATED);
    }

    private void assertCiphertextOf(String plaintext, Object storedValue) {
        byte[] stored = (byte[]) storedValue;
        byte[] plaintextBytes = plaintext.getBytes(UTF_8);

        assertEquals(plaintextBytes.length + AesGcmCryptoService.OVERHEAD_BYTES, stored.length);
        assertFalse(contains(stored, plaintextBytes), "a column holds its field in plain text");
    }

    /** True if {@code part} appears anywhere inside {@code whole}. */
    private boolean contains(byte[] whole, byte[] part) {
        for (int start = 0; start + part.length <= whole.length; start++) {
            boolean matches = true;
            for (int i = 0; i < part.length && matches; i++) {
                matches = whole[start + i] == part[i];
            }
            if (matches) {
                return true;
            }
        }
        return false;
    }

    private int countEntryRows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM entry", Integer.class);
    }

    // The column name is a constant from the test itself, never user input.
    private byte[] readColumn(String column, UUID entryId) {
        return jdbc.queryForObject(
                "SELECT " + column + " FROM entry WHERE id = ?", byte[].class, entryId);
    }

    private void writeColumn(String column, UUID entryId, byte[] value) {
        jdbc.update("UPDATE entry SET " + column + " = ? WHERE id = ?", value, entryId);
    }
}
