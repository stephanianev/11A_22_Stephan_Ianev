package com.stephanianev.vault.domain.exception;

/**
 * Thrown when an encrypted value cannot be decrypted: it was changed, cut short, moved to
 * another entry or field, or encrypted with a different key.
 *
 * <p>When unwrapping the data key, this is also how a wrong master password shows up,
 * because a wrong password gives a wrong key.
 *
 * <p>The message never contains key, plaintext or ciphertext bytes.
 */
public class TamperedDataException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message what failed, without any secret data
     * @param cause   the original crypto error, or {@code null} if there is none
     */
    public TamperedDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
