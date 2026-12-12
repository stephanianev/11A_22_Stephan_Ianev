package com.stephanianev.vault.domain.crypto;

import javax.crypto.SecretKey;

import com.stephanianev.vault.domain.exception.TamperedDataException;

/**
 * Encrypts and decrypts single values, such as one field of an entry or the wrapped data key.
 *
 * <p>Every value is bound to its place by its associated data, for example
 * {@code "<entryId>:password"}. A value only decrypts with the same associated data it
 * was encrypted with, so a ciphertext moved to another entry or field is rejected.
 */
public interface CryptoService {

    /**
     * Encrypts a value with a fresh random nonce.
     *
     * @param plaintext      the value to encrypt; may be empty
     * @param key            the key to encrypt with
     * @param associatedData where the value belongs, for example {@code "<entryId>:title"} in UTF-8;
     *                       it is not stored, but must be given again to decrypt
     * @return the nonce, then the ciphertext, then the authentication tag, in one array
     */
    byte[] encrypt(byte[] plaintext, SecretKey key, byte[] associatedData);

    /**
     * Decrypts a value made by {@link #encrypt} and checks that it was not changed.
     *
     * @param blob           the nonce, ciphertext and tag, as returned by {@link #encrypt}
     * @param key            the key the value was encrypted with
     * @param associatedData the same associated data that was used to encrypt
     * @return the original plaintext
     * @throws TamperedDataException if the value was changed, cut short, moved to another
     *                               place, or encrypted with a different key
     */
    byte[] decrypt(byte[] blob, SecretKey key, byte[] associatedData);
}
