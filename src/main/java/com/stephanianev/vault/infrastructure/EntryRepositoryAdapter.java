package com.stephanianev.vault.infrastructure;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stephanianev.vault.domain.model.VaultEntry;
import com.stephanianev.vault.domain.repository.EntryRepository;

/**
 * Implements {@link EntryRepository} with Spring Data JPA. Entries are encrypted by
 * {@link EntryMapper} before they reach the database and decrypted after loading.
 *
 * <p>{@code @Component}, not {@code @Repository}: see {@link VaultMetaRepositoryAdapter}.
 */
@Component
public class EntryRepositoryAdapter implements EntryRepository {

    private final EntryJpaRepository entryJpaRepository;
    private final CategoryJpaRepository categoryJpaRepository;
    private final EntryMapper mapper;

    public EntryRepositoryAdapter(EntryJpaRepository entryJpaRepository,
            CategoryJpaRepository categoryJpaRepository, EntryMapper mapper) {
        this.entryJpaRepository = entryJpaRepository;
        this.categoryJpaRepository = categoryJpaRepository;
        this.mapper = mapper;
    }

    /**
     * {@inheritDoc}
     *
     * <p>One transaction, so the category reference and the insert use the same database
     * session.
     */
    @Override
    @Transactional
    public void add(VaultEntry entry, SecretKey key) {
        EntryEntity row = new EntryEntity(entry.id());
        mapper.writeInto(entry, key, categoryOf(entry), row);
        entryJpaRepository.save(row);
    }

    /**
     * {@inheritDoc}
     *
     * <p>The row is loaded and changed inside one transaction. JPA notices the changed
     * fields and writes them when the transaction ends, so no explicit save is needed.
     */
    @Override
    @Transactional
    public void update(VaultEntry entry, SecretKey key) {
        EntryEntity row = entryJpaRepository.findById(entry.id())
                .orElseThrow(() -> new NoSuchElementException("No entry with id " + entry.id()));
        mapper.writeInto(entry, key, categoryOf(entry), row);
    }

    /**
     * {@inheritDoc}
     *
     * <p>If one entry cannot be decrypted, the whole call fails. Skipping it would hide
     * that the vault file was damaged or changed.
     */
    @Override
    public List<VaultEntry> findAll(SecretKey key) {
        List<VaultEntry> entries = new ArrayList<>();
        for (EntryEntity row : entryJpaRepository.findAll()) {
            entries.add(mapper.toEntry(row, key));
        }
        return entries;
    }

    @Override
    public Optional<VaultEntry> findById(UUID id, SecretKey key) {
        return entryJpaRepository.findById(id).map(row -> mapper.toEntry(row, key));
    }

    @Override
    public void deleteById(UUID id) {
        entryJpaRepository.deleteById(id);
    }

    /**
     * Returns a reference to the entry's category without loading it: only its id is
     * needed to store the entry.
     */
    private CategoryEntity categoryOf(VaultEntry entry) {
        return categoryJpaRepository.getReferenceById(entry.details().category().id());
    }
}
