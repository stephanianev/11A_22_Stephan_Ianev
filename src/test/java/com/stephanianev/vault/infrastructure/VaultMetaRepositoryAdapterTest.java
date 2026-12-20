package com.stephanianev.vault.infrastructure;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.persistence.autoconfigure.PersistenceExceptionTranslationAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.stephanianev.vault.domain.model.VaultMeta;

/**
 * Checks that the vault settings are stored unchanged and can never be overwritten (CF5).
 *
 * <p>Runs without a test transaction, like the console app; each test starts by deleting
 * the settings row.
 *
 * <p>{@code @DataJpaTest} leaves out Spring's exception translation, which the real app
 * has. It is imported here so the test sees the same exceptions as the app: if the adapter
 * were marked {@code @Repository}, a second save would throw Spring's
 * {@code InvalidDataAccessApiUsageException} instead of {@code IllegalStateException}.
 */
@DataJpaTest(showSql = false)
@ImportAutoConfiguration(PersistenceExceptionTranslationAutoConfiguration.class)
@Import(VaultMetaRepositoryAdapter.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class VaultMetaRepositoryAdapterTest {

    // Sizes from docs/database.md 4.1: a 16-byte salt and a 60-byte wrapped data key.
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int WRAPPED_DEK_LENGTH_BYTES = 60;

    @Autowired
    private VaultMetaRepositoryAdapter repository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void startWithNoVault() {
        jdbc.update("DELETE FROM vault_meta");
    }

    @Test
    void savedSettingsAreFoundUnchanged() {
        VaultMeta meta = settingsFilledWith((byte) 1);

        repository.save(meta);

        // Compared field by field: a record compares byte arrays by identity, not content.
        VaultMeta found = repository.find().orElseThrow();
        assertEquals(meta.kdfAlgorithm(), found.kdfAlgorithm());
        assertEquals(meta.kdfIterations(), found.kdfIterations());
        assertArrayEquals(meta.kdfSalt(), found.kdfSalt());
        assertArrayEquals(meta.wrappedDek(), found.wrappedDek());
        assertEquals(meta.schemaVersion(), found.schemaVersion());
    }

    @Test
    void noSettingsBeforeAVaultIsCreated() {
        assertTrue(repository.find().isEmpty());
    }

    @Test
    void secondSaveFailsAndKeepsTheFirstDataKey() {
        VaultMeta first = settingsFilledWith((byte) 1);
        repository.save(first);

        assertThrows(IllegalStateException.class,
                () -> repository.save(settingsFilledWith((byte) 2)));

        assertArrayEquals(first.wrappedDek(), repository.find().orElseThrow().wrappedDek());
    }

    /** Settings whose salt and wrapped key are filled with one value, so two differ clearly. */
    private VaultMeta settingsFilledWith(byte value) {
        byte[] salt = new byte[SALT_LENGTH_BYTES];
        byte[] wrappedDek = new byte[WRAPPED_DEK_LENGTH_BYTES];
        Arrays.fill(salt, value);
        Arrays.fill(wrappedDek, value);
        return new VaultMeta("PBKDF2WithHmacSHA256", 600_000, salt, wrappedDek, 1);
    }
}
