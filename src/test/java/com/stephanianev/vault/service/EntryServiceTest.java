package com.stephanianev.vault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.exception.VaultLockedException;
import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.domain.model.VaultEntry;
import com.stephanianev.vault.domain.repository.EntryRepository;

/**
 * Checks that a locked vault blocks every entry operation (CF1), that adding and editing
 * store the right entry (CF2), and that dates are cut to microseconds (CF3).
 *
 * <p>The database is replaced by a small in-memory repository, because these tests are
 * about what the service passes to storage, not about encryption.
 */
class EntryServiceTest {

    private static final Category GENERAL = new Category(Category.GENERAL_ID, "General", 365);

    private static final int DATA_KEY_LENGTH_BYTES = 32;

    // The clocks return nanoseconds; the service must cut them to microseconds (CF3).
    private static final Instant ADDED_AT = Instant.parse("2026-03-01T10:15:30.123456789Z");
    private static final Instant ADDED_AT_MICROS = Instant.parse("2026-03-01T10:15:30.123456Z");
    private static final Instant EDITED_AT = Instant.parse("2026-04-02T11:16:31.654321987Z");
    private static final Instant EDITED_AT_MICROS = Instant.parse("2026-04-02T11:16:31.654321Z");

    private static final EntryDetails MAIL =
            new EntryDetails("Mail", "https://mail.example", "steph", "first-secret", "", GENERAL);

    private final InMemoryEntryRepository repository = new InMemoryEntryRepository();
    private final KeySession keySession = new KeySession();

    @BeforeEach
    void unlock() {
        keySession.unlock(new byte[DATA_KEY_LENGTH_BYTES]);
    }

    // CF1
    @Test
    void addWhileLockedStoresNothing() {
        keySession.lock();

        assertThrows(VaultLockedException.class, () -> serviceAt(ADDED_AT).add(MAIL));

        assertTrue(repository.entries.isEmpty());
    }

    // CF1
    @Test
    void readingWhileLockedThrows() {
        VaultEntry added = serviceAt(ADDED_AT).add(MAIL);
        keySession.lock();
        EntryService service = serviceAt(EDITED_AT);

        assertThrows(VaultLockedException.class, service::findAll);
        assertThrows(VaultLockedException.class, () -> service.findById(added.id()));
    }

    // CF1
    @Test
    void editWhileLockedKeepsTheEntry() {
        VaultEntry added = serviceAt(ADDED_AT).add(MAIL);
        keySession.lock();
        EntryDetails renamed = withTitle(MAIL, "Webmail");

        assertThrows(VaultLockedException.class,
                () -> serviceAt(EDITED_AT).edit(added.id(), renamed));

        assertEquals(added, repository.entries.get(added.id()));
    }

    // CF1: deleting needs no key, so this check is easy to lose.
    @Test
    void deleteWhileLockedKeepsTheEntry() {
        VaultEntry added = serviceAt(ADDED_AT).add(MAIL);
        keySession.lock();

        assertThrows(VaultLockedException.class, () -> serviceAt(EDITED_AT).delete(added.id()));

        assertEquals(added, repository.entries.get(added.id()));
    }

    // CF2, CF3
    @Test
    void addStoresTheReturnedEntryWithAllDatesNow() {
        VaultEntry added = serviceAt(ADDED_AT).add(MAIL);

        assertEquals(added, repository.entries.get(added.id()));
        assertEquals(MAIL, added.details());
        assertEquals(ADDED_AT_MICROS, added.createdAt());
        assertEquals(ADDED_AT_MICROS, added.updatedAt());
        assertEquals(ADDED_AT_MICROS, added.passwordChangedAt());
    }

    // CF2: an old password must stay old when only the title changes.
    @Test
    void editWithSamePasswordKeepsThePasswordChangedDate() {
        VaultEntry added = serviceAt(ADDED_AT).add(MAIL);
        EntryDetails renamed = withTitle(MAIL, "Webmail");

        VaultEntry edited = serviceAt(EDITED_AT).edit(added.id(), renamed);

        assertEquals(edited, repository.entries.get(added.id()));
        assertEquals(added.id(), edited.id());
        assertEquals(renamed, edited.details());
        assertEquals(ADDED_AT_MICROS, edited.createdAt());
        assertEquals(EDITED_AT_MICROS, edited.updatedAt());
        assertEquals(ADDED_AT_MICROS, edited.passwordChangedAt());
    }

    // CF2
    @Test
    void editWithNewPasswordMovesThePasswordChangedDate() {
        VaultEntry added = serviceAt(ADDED_AT).add(MAIL);
        EntryDetails newPassword = new EntryDetails(MAIL.title(), MAIL.url(), MAIL.username(),
                "second-secret", MAIL.notes(), MAIL.category());

        VaultEntry edited = serviceAt(EDITED_AT).edit(added.id(), newPassword);

        assertEquals(edited, repository.entries.get(added.id()));
        assertEquals(ADDED_AT_MICROS, edited.createdAt());
        assertEquals(EDITED_AT_MICROS, edited.updatedAt());
        assertEquals(EDITED_AT_MICROS, edited.passwordChangedAt());
    }

    /** Each call gets its own fixed clock, so a test can add at one time and edit at another. */
    private EntryService serviceAt(Instant time) {
        Clock clock = Clock.fixed(time, ZoneOffset.UTC);
        return new EntryService(repository, keySession, clock);
    }

    private static EntryDetails withTitle(EntryDetails details, String title) {
        return new EntryDetails(title, details.url(), details.username(), details.password(),
                details.notes(), details.category());
    }

    /**
     * Keeps entries in a map. Like the real repository, it refuses to add an id twice and to
     * update an id that does not exist.
     */
    private static class InMemoryEntryRepository implements EntryRepository {

        private final Map<UUID, VaultEntry> entries = new HashMap<>();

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
            return new ArrayList<>(entries.values());
        }

        @Override
        public Optional<VaultEntry> findById(UUID id, SecretKey key) {
            return Optional.ofNullable(entries.get(id));
        }

        @Override
        public void deleteById(UUID id) {
            entries.remove(id);
        }
    }
}
