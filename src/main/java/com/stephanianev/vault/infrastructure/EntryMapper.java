package com.stephanianev.vault.infrastructure;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Component;

import com.stephanianev.vault.domain.crypto.CryptoService;
import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Converts between a decrypted {@link VaultEntry} and its encrypted {@link EntryEntity} row.
 *
 * <p>Each field is encrypted with the associated data {@code "<entryId>:<fieldName>"}
 * (design plan 6.2), so a ciphertext copied to another entry or another field fails to
 * decrypt.
 */
@Component
public class EntryMapper {

    // The field names are part of the encrypted data format (schema_version 1): every
    // stored field was encrypted with its name. Renaming one would make every existing
    // entry fail to decrypt.
    private static final String TITLE = "title";
    private static final String URL = "url";
    private static final String USERNAME = "username";
    private static final String PASSWORD = "password";
    private static final String NOTES = "notes";

    private final CryptoService cryptoService;

    public EntryMapper(CryptoService cryptoService) {
        this.cryptoService = cryptoService;
    }

    /**
     * Encrypts the entry's fields into a row and copies its dates and category.
     * Used for both a new row and an existing one that is being updated.
     *
     * @param entry    the decrypted entry
     * @param key      the unlocked data key
     * @param category the stored category the entry belongs to
     * @param target   the row to fill; its id must be the entry's id
     */
    public void writeInto(VaultEntry entry, SecretKey key, CategoryEntity category,
            EntryEntity target) {
        UUID id = entry.id();
        EntryDetails details = entry.details();

        target.setCategory(category);
        target.setTitleEnc(encrypt(details.title(), key, id, TITLE));
        target.setUrlEnc(encrypt(details.url(), key, id, URL));
        target.setUsernameEnc(encrypt(details.username(), key, id, USERNAME));
        target.setPasswordEnc(encrypt(details.password(), key, id, PASSWORD));
        target.setNotesEnc(encrypt(details.notes(), key, id, NOTES));
        target.setCreatedAt(entry.createdAt());
        target.setUpdatedAt(entry.updatedAt());
        target.setPasswordChangedAt(entry.passwordChangedAt());
    }

    /**
     * Decrypts a row into an entry. The row's category must already be loaded.
     *
     * @param row the stored row
     * @param key the unlocked data key
     * @return the decrypted entry
     * @throws TamperedDataException if a field was changed or moved, or the key is wrong
     */
    public VaultEntry toEntry(EntryEntity row, SecretKey key) {
        UUID id = row.getId();
        EntryDetails details = new EntryDetails(
                decrypt(row.getTitleEnc(), key, id, TITLE),
                decrypt(row.getUrlEnc(), key, id, URL),
                decrypt(row.getUsernameEnc(), key, id, USERNAME),
                decrypt(row.getPasswordEnc(), key, id, PASSWORD),
                decrypt(row.getNotesEnc(), key, id, NOTES),
                row.getCategory().toCategory());
        return new VaultEntry(id, details, row.getCreatedAt(), row.getUpdatedAt(),
                row.getPasswordChangedAt());
    }

    private byte[] encrypt(String value, SecretKey key, UUID entryId, String fieldName) {
        return cryptoService.encrypt(value.getBytes(UTF_8), key,
                associatedData(entryId, fieldName));
    }

    private String decrypt(byte[] stored, SecretKey key, UUID entryId, String fieldName) {
        byte[] plaintext = cryptoService.decrypt(stored, key, associatedData(entryId, fieldName));
        return new String(plaintext, UTF_8);
    }

    /** For example {@code "3f2a...:password"}, in UTF-8. */
    private byte[] associatedData(UUID entryId, String fieldName) {
        return (entryId + ":" + fieldName).getBytes(UTF_8);
    }
}
