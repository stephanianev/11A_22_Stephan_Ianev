package com.stephanianev.vault.infrastructure;

import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import com.stephanianev.vault.domain.crypto.KeyDerivation;

/**
 * Implements {@link KeyDerivation} with PBKDF2-HMAC-SHA256 from the JDK.
 *
 * <p>PBKDF2 hashes the password together with the salt many times on purpose. A normal
 * unlock waits for this once, but an attacker who guesses passwords has to wait for it on
 * every single guess.
 *
 * <p>The result is a 256-bit AES key, used as the key-encryption key that wraps the data key.
 */
@Component
public class Pbkdf2KeyDerivation implements KeyDerivation {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int KEY_LENGTH_BITS = 256;
    private static final String KEY_ALGORITHM = "AES";

    @Override
    public SecretKey derive(char[] masterPassword, byte[] salt, int iterations) {
        // PBEKeySpec works on its own copy of the password, so the caller's array is not
        // changed. That copy is cleared in the finally block below.
        PBEKeySpec spec = new PBEKeySpec(masterPassword, salt, iterations, KEY_LENGTH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            byte[] keyBytes = factory.generateSecret(spec).getEncoded();
            return toAesKey(keyBytes);
        } catch (GeneralSecurityException e) {
            // Every JDK must support PBKDF2WithHmacSHA256, so this means a broken Java runtime.
            throw new IllegalStateException("PBKDF2 key derivation is not available", e);
        } finally {
            spec.clearPassword();
        }
    }

    @Override
    public String algorithm() {
        return ALGORITHM;
    }

    /**
     * Wraps the raw key bytes in an AES key, then overwrites the raw bytes.
     *
     * <p>{@link SecretKeySpec} keeps its own copy, so clearing {@code keyBytes} afterwards is
     * safe. Clearing is best effort: the JDK's internal PBKDF2 key object still holds a copy
     * until it is garbage-collected, and Java gives no way to wipe it.
     */
    private SecretKey toAesKey(byte[] keyBytes) {
        try {
            return new SecretKeySpec(keyBytes, KEY_ALGORITHM);
        } finally {
            Arrays.fill(keyBytes, (byte) 0);
        }
    }
}
