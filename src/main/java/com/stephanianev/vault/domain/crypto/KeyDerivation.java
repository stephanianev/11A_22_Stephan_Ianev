package com.stephanianev.vault.domain.crypto;

import javax.crypto.SecretKey;

/**
 * Turns the master password into the key-encryption key (KEK) that wraps the data key.
 *
 * <p>The same password, salt and iteration count always give the same key, which is how
 * the vault is unlocked again later. The key itself is never stored.
 */
public interface KeyDerivation {

    /**
     * Derives a key from the master password.
     *
     * <p>The caller's {@code masterPassword} array is not changed. The caller must clear it
     * right after this call.
     *
     * @param masterPassword the master password as typed
     * @param salt           the random salt stored in the vault
     * @param iterations     how many times the hash is repeated; more makes guessing slower
     * @return the derived key-encryption key
     */
    SecretKey derive(char[] masterPassword, byte[] salt, int iterations);

    /**
     * Names the algorithm. The name is stored with each vault, so a later version of the app
     * can tell how the vault's key was derived.
     *
     * @return the JDK name of the algorithm, for example {@code "PBKDF2WithHmacSHA256"}
     */
    String algorithm();
}
