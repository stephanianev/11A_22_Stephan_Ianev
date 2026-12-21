package com.stephanianev.vault.service;

import java.util.Optional;

import com.stephanianev.vault.domain.model.VaultMeta;
import com.stephanianev.vault.domain.repository.VaultMetaRepository;

/**
 * Stands in for the database in tests. Keeps the settings in a field and, like the real
 * repository, never replaces them.
 */
public class InMemoryVaultMetaRepository implements VaultMetaRepository {

    private VaultMeta stored;

    @Override
    public Optional<VaultMeta> find() {
        return Optional.ofNullable(stored);
    }

    @Override
    public void save(VaultMeta meta) {
        if (stored != null) {
            throw new IllegalStateException("A vault already exists");
        }
        stored = meta;
    }
}
