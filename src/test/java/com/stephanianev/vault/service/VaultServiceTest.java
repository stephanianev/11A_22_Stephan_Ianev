package com.stephanianev.vault.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.exception.VaultLockedException;
import com.stephanianev.vault.domain.exception.WrongMasterPasswordException;
import com.stephanianev.vault.domain.model.VaultMeta;
import com.stephanianev.vault.domain.repository.VaultMetaRepository;
import com.stephanianev.vault.infrastructure.AesGcmCryptoService;
import com.stephanianev.vault.infrastructure.Pbkdf2KeyDerivation;

/**
 * Checks creating, unlocking and locking a vault (CF3 to CF6).
 *
 * <p>Uses the real crypto classes, so the tests prove that a password really opens the vault.
 * Only the database is replaced, by a small in-memory repository.
 */
class VaultServiceTest {

    private static final String PASSWORD = "correct horse battery staple";
    private static final String OTHER_PASSWORD = "another long passphrase";
    private static final String WEAK_PASSWORD = "short";

    private final InMemoryVaultMetaRepository repository = new InMemoryVaultMetaRepository();
    private final KeySession keySession = new KeySession();
    private final VaultService vaultService = new VaultService(repository,
            new Pbkdf2KeyDerivation(), new AesGcmCryptoService(),
            new PasswordStrengthRules(Set.of()), keySession);

    // CF3
    @Test
    void unlockingGivesTheSameDataKeyAsBefore() {
        vaultService.create(PASSWORD.toCharArray());
        byte[] originalKey = keySession.getKey().getEncoded();

        vaultService.lock();
        vaultService.unlock(PASSWORD.toCharArray());

        assertArrayEquals(originalKey, keySession.getKey().getEncoded());
    }

    // CF4
    @Test
    void wrongMasterPasswordKeepsTheVaultLocked() {
        vaultService.create(PASSWORD.toCharArray());
        vaultService.lock();
        char[] wrongPassword = OTHER_PASSWORD.toCharArray();

        assertThrows(WrongMasterPasswordException.class, () -> vaultService.unlock(wrongPassword));

        assertFalse(vaultService.isUnlocked());
        assertWiped(wrongPassword);
    }

    // CF5
    @Test
    void lockedVaultGivesNoKey() {
        vaultService.create(PASSWORD.toCharArray());
        assertTrue(vaultService.isUnlocked());

        vaultService.lock();

        assertThrows(VaultLockedException.class, keySession::getKey);
    }

    // CF6
    @Test
    void weakMasterPasswordCreatesNoVault() {
        char[] weakPassword = WEAK_PASSWORD.toCharArray();

        assertThrows(IllegalArgumentException.class, () -> vaultService.create(weakPassword));

        assertFalse(vaultService.vaultExists());
        assertFalse(vaultService.isUnlocked());
        assertWiped(weakPassword);
    }

    // CF6
    @Test
    void secondCreateFailsAndKeepsTheExistingVault() {
        vaultService.create(PASSWORD.toCharArray());
        byte[] originalKey = keySession.getKey().getEncoded();
        vaultService.lock();

        assertThrows(IllegalStateException.class,
                () -> vaultService.create(OTHER_PASSWORD.toCharArray()));

        assertFalse(vaultService.isUnlocked());
        vaultService.unlock(PASSWORD.toCharArray());
        assertArrayEquals(originalKey, keySession.getKey().getEncoded());
    }

    private void assertWiped(char[] password) {
        assertArrayEquals(new char[password.length], password);
    }

    /** Keeps the settings in a field and, like the real one, never replaces them. */
    private static class InMemoryVaultMetaRepository implements VaultMetaRepository {

        private VaultMeta stored;

        @Override
        public Optional<VaultMeta> find() {
            return Optional.ofNullable(stored);
        }

        @Override
        public void save(VaultMeta meta) {
            if (stored != null) {
                throw new IllegalStateException("A vault already exists");
            }
            stored = meta;
        }
    }
}
