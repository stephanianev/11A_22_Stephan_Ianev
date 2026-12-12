package com.stephanianev.vault.infrastructure;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.exception.TamperedDataException;

/**
 * Checks the security properties the vault relies on from {@link AesGcmCryptoService}:
 * values come back unchanged, any change is detected, a value only decrypts in its own
 * entry and field, and nonces never repeat.
 *
 * <p>Every test uses a fresh random key, so no test depends on another.
 */
class AesGcmCryptoServiceTest {

    private static final int AES_256_KEY_LENGTH_BYTES = 32;
    private static final int ENCRYPTION_COUNT = 1_000;

    /** Contains non-ASCII characters, so it takes more bytes than characters in UTF-8. */
    private static final byte[] PASSWORD = "correct-hörse-battery-€".getBytes(UTF_8);

    private final AesGcmCryptoService cryptoService = new AesGcmCryptoService();
    private final SecretKey key = randomKey();
    private final UUID entryId = UUID.randomUUID();

    // CF1
    @Test
    void decryptingReturnsTheOriginalValue() {
        byte[] blob = cryptoService.encrypt(PASSWORD, key, associatedData(entryId, "password"));

        byte[] decrypted = cryptoService.decrypt(blob, key, associatedData(entryId, "password"));

        assertArrayEquals(PASSWORD, decrypted);
    }

    // CF1. Empty optional fields are encrypted too (docs/database.md 4.3).
    @Test
    void emptyValueIsEncryptedAndDecryptsToEmpty() {
        byte[] empty = new byte[0];

        byte[] blob = cryptoService.encrypt(empty, key, associatedData(entryId, "notes"));
        byte[] decrypted = cryptoService.decrypt(blob, key, associatedData(entryId, "notes"));

        assertEquals(AesGcmCryptoService.OVERHEAD_BYTES, blob.length);
        assertArrayEquals(empty, decrypted);
    }

    // CF1. The column sizes in docs/database.md (D3) rely on exactly 28 extra bytes.
    // 28 is written out instead of using OVERHEAD_BYTES, so the test also fails if that
    // constant is ever changed by mistake.
    @Test
    void encryptedValueIsExactly28BytesLongerThanThePlaintext() {
        byte[] blob = cryptoService.encrypt(PASSWORD, key, associatedData(entryId, "password"));

        assertEquals(PASSWORD.length + 28, blob.length);
    }

    // CF2
    @Test
    void changedByteInTheNonceIsDetected() {
        assertChangedByteIsDetected(0);
    }

    // CF2
    @Test
    void changedByteInTheCiphertextIsDetected() {
        assertChangedByteIsDetected(AesGcmCryptoService.NONCE_LENGTH_BYTES);
    }

    // CF2
    @Test
    void changedByteInTheTagIsDetected() {
        int lastByte = PASSWORD.length + AesGcmCryptoService.OVERHEAD_BYTES - 1;
        assertChangedByteIsDetected(lastByte);
    }

    // CF2. Shorter than 28 bytes cannot even hold a nonce and a tag.
    @Test
    void valueCutShorterThan28BytesIsRejected() {
        byte[] blob = cryptoService.encrypt(PASSWORD, key, associatedData(entryId, "password"));
        byte[] cutBlob = Arrays.copyOf(blob, AesGcmCryptoService.OVERHEAD_BYTES - 1);

        assertThrows(TamperedDataException.class,
                () -> cryptoService.decrypt(cutBlob, key, associatedData(entryId, "password")));
    }

    // CF2
    @Test
    void decryptingWithADifferentKeyIsRejected() {
        byte[] blob = cryptoService.encrypt(PASSWORD, key, associatedData(entryId, "password"));
        SecretKey otherKey = randomKey();

        assertThrows(TamperedDataException.class,
                () -> cryptoService.decrypt(blob, otherKey, associatedData(entryId, "password")));
    }

    // CF3
    @Test
    void valueMovedToAnotherEntryIsRejected() {
        byte[] blob = cryptoService.encrypt(PASSWORD, key, associatedData(entryId, "password"));
        UUID otherEntryId = UUID.randomUUID();

        assertThrows(TamperedDataException.class,
                () -> cryptoService.decrypt(blob, key, associatedData(otherEntryId, "password")));
    }

    // CF3
    @Test
    void valueMovedToAnotherFieldIsRejected() {
        byte[] blob = cryptoService.encrypt(PASSWORD, key, associatedData(entryId, "password"));

        assertThrows(TamperedDataException.class,
                () -> cryptoService.decrypt(blob, key, associatedData(entryId, "username")));
    }

    // CF4. A repeated nonce under the same key would break AES-GCM completely.
    @Test
    void encryptingTheSameValueManyTimesNeverRepeatsANonce() {
        Set<String> nonces = new HashSet<>();

        for (int i = 0; i < ENCRYPTION_COUNT; i++) {
            byte[] blob = cryptoService.encrypt(PASSWORD, key, associatedData(entryId, "password"));
            byte[] nonce = Arrays.copyOf(blob, AesGcmCryptoService.NONCE_LENGTH_BYTES);
            nonces.add(HexFormat.of().formatHex(nonce));
        }

        assertEquals(ENCRYPTION_COUNT, nonces.size());
    }

    // ---------- Helpers ----------

    /** Encrypts the password, flips every bit of one byte, and expects decryption to fail. */
    private void assertChangedByteIsDetected(int position) {
        byte[] blob = cryptoService.encrypt(PASSWORD, key, associatedData(entryId, "password"));
        blob[position] = (byte) ~blob[position];

        assertThrows(TamperedDataException.class,
                () -> cryptoService.decrypt(blob, key, associatedData(entryId, "password")));
    }

    /** Builds the associated data in the format from design plan 6.2: "<entryId>:<fieldName>". */
    private static byte[] associatedData(UUID id, String fieldName) {
        return (id + ":" + fieldName).getBytes(UTF_8);
    }

    private static SecretKey randomKey() {
        byte[] keyBytes = new byte[AES_256_KEY_LENGTH_BYTES];
        new SecureRandom().nextBytes(keyBytes);
        return new SecretKeySpec(keyBytes, "AES");
    }
}
