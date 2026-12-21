package com.stephanianev.vault.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.exception.VaultLockedException;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.domain.model.VaultEntry;
import com.stephanianev.vault.domain.repository.EntryRepository;

/**
 * Adds, lists, edits and deletes entries while the vault is unlocked.
 *
 * <p>Every method asks {@link KeySession} for the key first, so a locked vault always gives
 * {@link VaultLockedException}. The service keeps no entries in fields: each call loads what it
 * needs and lets it go, so the service holds no decrypted entries after a call. The
 * decrypted values are {@code String}s, which Java cannot wipe, so they stay in memory
 * until they are garbage-collected.
 */
@Service
public class EntryService {

    /**
     * Sorts by title, ignoring case, so "bank" and "Bank" stand together. Entries with the
     * same title keep the order in which they were added.
     */
    private static final Comparator<VaultEntry> BY_TITLE_THEN_CREATION_DATE =
            Comparator.comparing((VaultEntry entry) -> entry.details().title(),
                    String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(VaultEntry::createdAt);

    private final EntryRepository entryRepository;
    private final KeySession keySession;
    private final Clock clock;

    public EntryService(EntryRepository entryRepository, KeySession keySession, Clock clock) {
        this.entryRepository = entryRepository;
        this.keySession = keySession;
        this.clock = clock;
    }

    /**
     * Creates and stores a new entry with a random id. All three dates are set to now.
     *
     * @param details what the user filled in
     * @return the stored entry
     * @throws VaultLockedException if the vault is locked
     */
    public VaultEntry add(EntryDetails details) {
        SecretKey key = keySession.getKey();
        Instant now = now();
        VaultEntry entry = new VaultEntry(UUID.randomUUID(), details, now, now, now);
        entryRepository.add(entry, key);
        return entry;
    }

    /**
     * Loads every entry, sorted by title and then by creation date.
     *
     * @return all entries, or an empty list if there are none
     * @throws VaultLockedException  if the vault is locked
     * @throws TamperedDataException if any entry is damaged; then no entry is returned
     */
    public List<VaultEntry> findAll() {
        SecretKey key = keySession.getKey();
        // A copy, because the repository does not promise a list that can be sorted.
        List<VaultEntry> entries = new ArrayList<>(entryRepository.findAll(key));
        entries.sort(BY_TITLE_THEN_CREATION_DATE);
        return entries;
    }

    /**
     * Loads one entry.
     *
     * @param id the id of the entry
     * @return the entry
     * @throws VaultLockedException   if the vault is locked
     * @throws NoSuchElementException if no entry has this id
     * @throws TamperedDataException  if the entry is damaged
     */
    public VaultEntry findById(UUID id) {
        SecretKey key = keySession.getKey();
        return load(id, key);
    }

    /**
     * Replaces the details of an entry. The id and creation date stay the same, and the
     * password-changed date moves only if the password changed (see {@link VaultEntry#edit}).
     *
     * @param id         the id of the entry
     * @param newDetails the details after the edit
     * @return the stored entry
     * @throws VaultLockedException   if the vault is locked
     * @throws NoSuchElementException if no entry has this id
     * @throws TamperedDataException  if the stored entry is damaged
     */
    public VaultEntry edit(UUID id, EntryDetails newDetails) {
        SecretKey key = keySession.getKey();
        VaultEntry edited = load(id, key).edit(newDetails, now());
        entryRepository.update(edited, key);
        return edited;
    }

    /**
     * Deletes an entry. Does nothing if no entry has this id.
     *
     * <p>The entry is not loaded first. Loading means decrypting, and a damaged entry could
     * then never be deleted.
     *
     * @param id the id of the entry
     * @throws VaultLockedException if the vault is locked
     */
    public void delete(UUID id) {
        // Deleting needs no key, but without this call entries could be deleted while the
        // vault is locked. getKey() throws VaultLockedException then; the key is not used.
        keySession.getKey();
        entryRepository.deleteById(id);
    }

    private VaultEntry load(UUID id, SecretKey key) {
        return entryRepository.findById(id, key)
                .orElseThrow(() -> new NoSuchElementException("No entry with id " + id));
    }

    /**
     * The clock can give nanoseconds, but the database keeps only microseconds. Without
     * cutting, the entry returned by {@link #add} would differ from the same entry loaded
     * later.
     */
    private Instant now() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
