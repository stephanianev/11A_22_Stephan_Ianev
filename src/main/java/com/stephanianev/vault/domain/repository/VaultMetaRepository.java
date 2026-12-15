package com.stephanianev.vault.domain.repository;

import java.util.Optional;

import com.stephanianev.vault.domain.model.VaultMeta;

/**
 * Stores the settings needed to unlock the vault. There is at most one set of them,
 * because one database file is one vault.
 */
public interface VaultMetaRepository {

    /**
     * Loads the vault settings.
     *
     * <p>This is also how the app knows whether a vault exists. The database file cannot
     * tell, because it is created on the first start, before the user creates a vault.
     *
     * @return the settings, or empty if no vault has been created yet
     */
    Optional<VaultMeta> find();

    /**
     * Saves the settings of a newly created vault. Never replaces existing settings: they
     * hold the only copy of the data key, so overwriting them would make every stored
     * entry impossible to decrypt.
     *
     * @param meta the settings to store
     * @throws IllegalStateException if a vault already exists
     */
    void save(VaultMeta meta);
}
