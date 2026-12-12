package com.stephanianev.vault.infrastructure;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.security.SecureRandom;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.exception.TamperedDataException;

/**
 * Checks that only the right master password unlocks the vault (CF5).
 *
 * <p>Each test does what create and unlock will do in week 2: derive a key-encryption key
 * from the master password, wrap a random data key with it, then derive again from a
 * typed password and try to unwrap the data key.
 */
class Pbkdf2KeyDerivationTest {

    /**
     * Far below the real count of about 600,000, so the tests stay fast. The count only
     * changes how slow each guess is, not whether a wrong password is detected.
     */
    private static final int TEST_ITERATIONS = 1_000;

    /** Sizes from docs/database.md: kdf_salt holds a 16-byte salt, the data key is 256 bits. */
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int DATA_KEY_LENGTH_BYTES = 32;

    /** The associated data of the wrapped data key (design plan 6.2). */
    private static final byte[] DATA_KEY_ASSOCIATED_DATA = "vault_meta:dek".getBytes(UTF_8);

    private static final String MASTER_PASSWORD = "correct-horse-battery-staple";

    private final Pbkdf2KeyDerivation keyDerivation = new Pbkdf2KeyDerivation();
    private final AesGcmCryptoService cryptoService = new AesGcmCryptoService();
    private final SecureRandom secureRandom = new SecureRandom();

    private byte[] salt;
    private byte[] dataKey;
    private byte[] wrappedDataKey;

    @BeforeEach
    void createVaultWithMasterPassword() {
        salt = randomBytes(SALT_LENGTH_BYTES);
        dataKey = randomBytes(DATA_KEY_LENGTH_BYTES);

        SecretKey keyEncryptionKey = derive(MASTER_PASSWORD);
        wrappedDataKey = cryptoService.encrypt(dataKey, keyEncryptionKey, DATA_KEY_ASSOCIATED_DATA);
    }

    // CF5
    @Test
    void rightMasterPasswordUnwrapsTheDataKey() {
        SecretKey keyEncryptionKey = derive(MASTER_PASSWORD);

        byte[] unwrapped = cryptoService.decrypt(
                wrappedDataKey, keyEncryptionKey, DATA_KEY_ASSOCIATED_DATA);

        assertArrayEquals(dataKey, unwrapped);
    }

    // CF5
    @Test
    void wrongMasterPasswordCannotUnwrapTheDataKey() {
        SecretKey wrongKey = derive("not-the-master-password");

        assertThrows(TamperedDataException.class,
                () -> cryptoService.decrypt(wrappedDataKey, wrongKey, DATA_KEY_ASSOCIATED_DATA));
    }

    // CF5, the closest miss: the same password with one letter in a different case.
    @Test
    void masterPasswordWithDifferentCaseCannotUnwrapTheDataKey() {
        SecretKey wrongKey = derive("Correct-horse-battery-staple");

        assertThrows(TamperedDataException.class,
                () -> cryptoService.decrypt(wrappedDataKey, wrongKey, DATA_KEY_ASSOCIATED_DATA));
    }

    // ---------- Helpers ----------

    /** Derives the key from a typed password, using the salt of the vault created above. */
    private SecretKey derive(String typedPassword) {
        return keyDerivation.derive(typedPassword.toCharArray(), salt, TEST_ITERATIONS);
    }

    private byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        secureRandom.nextBytes(bytes);
        return bytes;
    }
}
