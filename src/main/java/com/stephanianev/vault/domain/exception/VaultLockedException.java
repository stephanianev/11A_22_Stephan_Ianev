package com.stephanianev.vault.domain.exception;

/**
 * Thrown when something needs the data key while the vault is locked. The user has to enter
 * the master password first.
 */
public class VaultLockedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public VaultLockedException() {
        super("The vault is locked");
    }
}
