package com.stephanianev.vault.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.model.VaultEntry;
import com.stephanianev.vault.domain.repository.EntryRepository;

/**
 * Stands in for the database in tests. Keeps entries in a map without encrypting them.
 * Like the real repository, it refuses to add an id twice and to update an id that does not
 * exist.
 */
public class InMemoryEntryRepository implements EntryRepository {

    private final Map<UUID, VaultEntry> entries = new HashMap<>();
    private boolean damaged;

    /** From now on, reading fails as it does when the vault file was changed. */
    public void simulateDamagedFile() {
        damaged = true;
    }

    /** Reads what is stored, without a key and even if the vault is locked. */
    public Optional<VaultEntry> storedEntry(UUID id) {
        return Optional.ofNullable(entries.get(id));
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    @Override
    public void add(VaultEntry entry, SecretKey key) {
        if (entries.containsKey(entry.id())) {
            throw new IllegalStateException("Entry already exists");
        }
        entries.put(entry.id(), entry);
    }

    @Override
    public void update(VaultEntry entry, SecretKey key) {
        if (!entries.containsKey(entry.id())) {
            throw new NoSuchElementException("No entry with id " + entry.id());
        }
        entries.put(entry.id(), entry);
    }

    @Override
    public List<VaultEntry> findAll(SecretKey key) {
        failIfDamaged();
        return new ArrayList<>(entries.values());
    }

    @Override
    public Optional<VaultEntry> findById(UUID id, SecretKey key) {
        failIfDamaged();
        return Optional.ofNullable(entries.get(id));
    }

    @Override
    public void deleteById(UUID id) {
        entries.remove(id);
    }

    private void failIfDamaged() {
        if (damaged) {
            throw new TamperedDataException("Simulated damaged entry", null);
        }
    }
}
