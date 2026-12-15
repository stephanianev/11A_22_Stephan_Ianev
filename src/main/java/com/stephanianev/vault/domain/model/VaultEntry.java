package com.stephanianev.vault.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * One stored credential with its values decrypted. It exists only in memory; the database
 * holds the encrypted version.
 *
 * @param id                created by the app before the entry is first encrypted, and never
 *                          changed, because every encrypted field is bound to it
 * @param details           what the user filled in
 * @param createdAt         when the entry was added
 * @param updatedAt         when anything in the entry was last edited
 * @param passwordChangedAt when the password itself last changed; the old-password check reads it
 */
public record VaultEntry(
        UUID id,
        EntryDetails details,
        Instant createdAt,
        Instant updatedAt,
        Instant passwordChangedAt) {

    /**
     * Returns a copy of this entry with new details. This entry is not changed.
     *
     * <p>The password-changed date moves only if the password is different. Otherwise
     * correcting a title would make an old password look new to the audit.
     *
     * @param newDetails the details after the edit
     * @param now        the time of the edit
     * @return the edited entry, with the same id and creation date
     */
    public VaultEntry edit(EntryDetails newDetails, Instant now) {
        boolean samePassword = newDetails.password().equals(details.password());
        Instant newPasswordChangedAt = samePassword ? passwordChangedAt : now;
        return new VaultEntry(id, newDetails, createdAt, now, newPasswordChangedAt);
    }

    /** Prints only the id, so an entry that ends up in a log reveals nothing the user typed. */
    @Override
    public String toString() {
        return "VaultEntry[id=" + id + "]";
    }
}
