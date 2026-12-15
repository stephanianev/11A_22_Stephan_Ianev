package com.stephanianev.vault.domain.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Stores entries. Callers work with decrypted entries; the implementation encrypts them
 * when saving and decrypts them when loading.
 *
 * <p>Methods that encrypt or decrypt take the data key as a parameter, so storage never
 * has to know where the unlocked key is kept.
 */
public interface EntryRepository {

    /**
     * Saves a new entry, or replaces the stored entry that has the same id.
     *
     * @param entry the entry to encrypt and store
     * @param key   the unlocked data key
     */
    void save(VaultEntry entry, SecretKey key);

    /**
     * Loads and decrypts every entry.
     *
     * @param key the unlocked data key
     * @return all entries, or an empty list if there are none
     * @throws TamperedDataException if a stored field was changed or moved, or the key is wrong
     */
    List<VaultEntry> findAll(SecretKey key);

    /**
     * Loads and decrypts one entry.
     *
     * @param id  the id of the entry
     * @param key the unlocked data key
     * @return the entry, or empty if no entry has this id
     * @throws TamperedDataException if a stored field was changed or moved, or the key is wrong
     */
    Optional<VaultEntry> findById(UUID id, SecretKey key);

    /**
     * Deletes one entry. Does nothing if no entry has this id.
     *
     * <p>Needs no key, because nothing has to be decrypted to delete a row.
     *
     * @param id the id of the entry
     */
    void deleteById(UUID id);
}
