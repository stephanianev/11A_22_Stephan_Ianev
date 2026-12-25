package com.stephanianev.vault.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.AuditScorer;
import com.stephanianev.vault.domain.audit.OldPasswordCheck;
import com.stephanianev.vault.domain.audit.PasswordStrengthEstimator;
import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.audit.ReusedPasswordCheck;
import com.stephanianev.vault.domain.audit.SimilarPasswordCheck;
import com.stephanianev.vault.domain.audit.UsernameInPasswordCheck;
import com.stephanianev.vault.domain.audit.WeakPasswordCheck;
import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.service.AuditService;
import com.stephanianev.vault.service.EntryService;
import com.stephanianev.vault.service.InMemoryCategoryRepository;
import com.stephanianev.vault.service.InMemoryEntryRepository;
import com.stephanianev.vault.service.KeySession;

/**
 * Checks that the audit screen shows the score and findings but never a password (CF3), and
 * that an empty vault and a damaged vault file each give a clear message (CF4).
 *
 * <p>Uses the real audit service and all five checks, with in-memory repositories.
 */
class AuditMenuTest {

    private static final int DATA_KEY_LENGTH_BYTES = 32;
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-06-30T12:00:00Z"), ZoneOffset.UTC);
    private static final Category GENERAL = InMemoryCategoryRepository.GENERAL;

    private static final String SHARED_PASSWORD = "Tq7#vLm2@xRw9!pZ";
    private static final String SHORT_PASSWORD = "12345";
    private static final String USERNAME_PASSWORD = "Xy#Steph-2024!long";

    private final InMemoryEntryRepository repository = new InMemoryEntryRepository();
    private final KeySession keySession = new KeySession();
    private final EntryService entryService = new EntryService(repository, keySession, CLOCK);
    private final AuditService auditService = new AuditService(entryService,
            List.of(new WeakPasswordCheck(new PasswordStrengthRules(Set.of()),
                            new PasswordStrengthEstimator(Set.of("password", "falcon"))),
                    new ReusedPasswordCheck(), new SimilarPasswordCheck(), new OldPasswordCheck(),
                    new UsernameInPasswordCheck()),
            new AuditScorer(), CLOCK);
    private final FakeConsoleIO io = new FakeConsoleIO();
    private final AuditMenu menu = new AuditMenu(new MenuConsole(io), auditService);

    @BeforeEach
    void unlock() {
        keySession.unlock(new byte[DATA_KEY_LENGTH_BYTES]);
    }

    // CF3: Mail and Shop share a password (100 - 30 = 70 each), Phone is weak (strength 8) and
    // Forum contains its username (100 - 15 = 85): (70 + 70 + 8 + 85) / 4 = 58.25.
    @Test
    void auditShowsScoreAndFindingsButNoPassword() {
        addEntry("Mail", "", SHARED_PASSWORD);
        addEntry("Shop", "", SHARED_PASSWORD);
        addEntry("Phone", "", SHORT_PASSWORD);
        addEntry("Forum", "steph", USERNAME_PASSWORD);

        menu.run();

        String output = io.output();
        assertTrue(output.contains("Score:                       58 / 100"));
        assertTrue(output.contains("Phone   8 / 100"));
        assertTrue(output.contains("Mail   70 / 100"));
        assertTrue(output.contains("HIGH     -30  Reused password"));
        assertTrue(output.contains("Entries with a High finding: 3"));
        assertTrue(output.contains("Weak password: shorter than 12 characters"));
        assertTrue(output.contains("Reused password: also used for Shop."));
        assertTrue(output.contains("The password contains its username."));
        assertFalse(output.contains(SHARED_PASSWORD));
        assertFalse(output.contains(SHORT_PASSWORD));
        assertFalse(output.contains(USERNAME_PASSWORD));
    }

    // Audit rating CF3: these findings are about pieces of a password, so they are the most
    // likely to show one by mistake.
    @Test
    void findingsNeverShowAPieceOfThePassword() {
        addEntry("Mail", "", "Falcon#2023");
        addEntry("Shop", "", "falcon#2024!");

        menu.run();

        String output = io.output().toLowerCase();
        assertTrue(output.contains("contains a common word, contains a year"));
        assertTrue(output.contains("similar password: almost the same as for shop."));
        assertFalse(output.contains("falcon"));
        assertFalse(output.contains("2023"));
        assertFalse(output.contains("2024"));
    }

    // Audit rating CF6: the lowest score comes first, and equal scores stay sorted by title.
    @Test
    void entriesAreListedFromTheLowestScoreUp() {
        addEntry("Bank", "bob", "Tq7#bob-Lm2@xRw9");
        addEntry("Mail", "", SHARED_PASSWORD);
        addEntry("Shop", "", SHARED_PASSWORD);
        addEntry("Work", "", SHORT_PASSWORD);

        menu.run();

        String output = io.output();
        int work = output.indexOf("Work   8 / 100");
        int mail = output.indexOf("Mail   70 / 100");
        int shop = output.indexOf("Shop   70 / 100");
        int bank = output.indexOf("Bank   85 / 100");
        assertTrue(work >= 0 && work < mail && mail < shop && shop < bank, output);
    }

    // CF4
    @Test
    void emptyVaultSaysThereIsNothingToAudit() {
        menu.run();

        assertTrue(io.output().contains("No entries to audit."));
    }

    // CF4: run() returns normally, so the app goes back to the main menu.
    @Test
    void damagedVaultFileShowsAMessageInsteadOfCrashing() {
        addEntry("Mail", "", SHARED_PASSWORD);
        repository.simulateDamagedFile();

        menu.run();

        String output = io.output();
        assertTrue(output.contains("damaged"));
        assertFalse(output.contains("Exception"));
        assertFalse(output.contains(SHARED_PASSWORD));
    }

    private void addEntry(String title, String username, String password) {
        entryService.add(new EntryDetails(title, "", username, password, "", GENERAL));
    }
}
