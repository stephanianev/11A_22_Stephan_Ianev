package com.stephanianev.vault.domain.exception;

/**
 * Thrown when the vault cannot be unlocked with the given master password.
 *
 * <p>A damaged data key in the vault file looks exactly the same: in both cases the data key
 * fails to decrypt, and AES-GCM does not say why.
 */
public class WrongMasterPasswordException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * @param cause the failed decryption of the data key
     */
    public WrongMasterPasswordException(Throwable cause) {
        super("Wrong master password", cause);
    }
}
