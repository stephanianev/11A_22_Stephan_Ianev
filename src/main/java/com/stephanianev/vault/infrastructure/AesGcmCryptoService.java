package com.stephanianev.vault.infrastructure;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import org.springframework.stereotype.Component;

import com.stephanianev.vault.domain.crypto.CryptoService;
import com.stephanianev.vault.domain.exception.TamperedDataException;

/**
 * Implements {@link CryptoService} with AES-256-GCM from the JDK.
 *
 * <p>GCM both encrypts and adds an authentication tag. On decryption the tag is checked
 * first, so any change to the stored bytes, a different key or different associated data
 * makes decryption fail instead of returning garbage.
 *
 * <p>Stored layout of one value:
 * <pre>
 *   [ nonce: 12 bytes ][ ciphertext: same length as the plaintext ][ tag: 16 bytes ]
 * </pre>
 * So a stored value is always the plaintext length plus 28 bytes. The column sizes in
 * V1__create_schema.sql rely on this.
 */
@Component
public class AesGcmCryptoService implements CryptoService {

    /** 12 bytes is the nonce size GCM is designed for (NIST SP 800-38D). */
    static final int NONCE_LENGTH_BYTES = 12;

    /** 128 bits is the full, strongest GCM tag size. */
    private static final int TAG_LENGTH_BITS = 128;
    private static final int TAG_LENGTH_BYTES = TAG_LENGTH_BITS / Byte.SIZE;

    /** How many bytes encryption adds to every value: the nonce plus the tag. */
    static final int OVERHEAD_BYTES = NONCE_LENGTH_BYTES + TAG_LENGTH_BYTES;

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    // SecureRandom is safe to share between threads, unlike Cipher (see createCipher).
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    public byte[] encrypt(byte[] plaintext, SecretKey key, byte[] associatedData) {
        // A new random nonce every time. Reusing a nonce with the same key would let an
        // attacker recover plaintext and forge tags, so it is never taken from a counter
        // or from the data itself.
        byte[] nonce = new byte[NONCE_LENGTH_BYTES];
        secureRandom.nextBytes(nonce);

        Cipher cipher = createCipher(Cipher.ENCRYPT_MODE, key, nonce, associatedData);
        byte[] ciphertextAndTag = finish(cipher, plaintext);

        // Java's GCM already appends the tag to the ciphertext; only the nonce is put in front.
        byte[] blob = new byte[nonce.length + ciphertextAndTag.length];
        System.arraycopy(nonce, 0, blob, 0, nonce.length);
        System.arraycopy(ciphertextAndTag, 0, blob, nonce.length, ciphertextAndTag.length);
        return blob;
    }

    @Override
    public byte[] decrypt(byte[] blob, SecretKey key, byte[] associatedData) {
        // Even an empty plaintext gives 28 bytes, so anything shorter was cut or damaged.
        if (blob.length < OVERHEAD_BYTES) {
            throw new TamperedDataException("Encrypted value is too short to be valid", null);
        }

        byte[] nonce = Arrays.copyOfRange(blob, 0, NONCE_LENGTH_BYTES);
        Cipher cipher = createCipher(Cipher.DECRYPT_MODE, key, nonce, associatedData);

        try {
            int ciphertextAndTagLength = blob.length - NONCE_LENGTH_BYTES;
            return cipher.doFinal(blob, NONCE_LENGTH_BYTES, ciphertextAndTagLength);
        } catch (AEADBadTagException e) {
            // The tag check cannot tell the causes apart: changed bytes, a wrong key and
            // wrong associated data all look the same to it.
            throw new TamperedDataException(
                    "Encrypted value was changed, moved, or the key is wrong", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM decryption failed unexpectedly", e);
        }
    }

    /**
     * Creates a cipher ready to encrypt or decrypt one value.
     *
     * <p>A new {@link Cipher} is created for every call because a Cipher object is not
     * thread-safe. The app has only one thread today, but this class would stay safe if an
     * auto-lock timer (E2, not built) ever added a second one.
     */
    private Cipher createCipher(int mode, SecretKey key, byte[] nonce, byte[] associatedData) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(mode, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(associatedData);
            return cipher;
        } catch (InvalidKeyException e) {
            throw new IllegalArgumentException("The key is not a valid AES key", e);
        } catch (GeneralSecurityException e) {
            // Every JDK must support AES-GCM, so this means a broken Java runtime.
            throw new IllegalStateException("AES-GCM is not available in this Java runtime", e);
        }
    }

    /** Runs encryption to the end and returns the ciphertext with the tag appended. */
    private byte[] finish(Cipher cipher, byte[] plaintext) {
        try {
            return cipher.doFinal(plaintext);
        } catch (GeneralSecurityException e) {
            // Encryption has no tag to check, so this only fails if the runtime is broken.
            throw new IllegalStateException("AES-GCM encryption failed unexpectedly", e);
        }
    }
}
