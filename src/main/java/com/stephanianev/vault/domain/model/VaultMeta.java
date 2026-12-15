package com.stephanianev.vault.domain.model;

/**
 * The settings needed to unlock the vault: how to derive the key-encryption key from the
 * master password, and the data key encrypted with it.
 *
 * <p>Nothing here is secret. These values are stored as they are in the vault file, and the
 * data key is useless without the master password.
 *
 * @param kdfAlgorithm  the JDK name of the key-derivation algorithm
 * @param kdfIterations how many times the key derivation repeats its hash
 * @param kdfSalt       the random salt for the key derivation
 * @param wrappedDek    the data encryption key (DEK), encrypted with the key-encryption key
 * @param schemaVersion the version of the encrypted data format; not the version of the SQL
 *                      schema, which Flyway tracks
 */
public record VaultMeta(
        String kdfAlgorithm,
        int kdfIterations,
        byte[] kdfSalt,
        byte[] wrappedDek,
        int schemaVersion) {
}
