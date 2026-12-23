package com.stephanianev.vault.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.generator.PasswordGenerator;
import com.stephanianev.vault.domain.generator.PasswordPolicy;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.domain.model.VaultEntry;
import com.stephanianev.vault.service.CategoryService;
import com.stephanianev.vault.service.EntryService;
import com.stephanianev.vault.service.InMemoryCategoryRepository;
import com.stephanianev.vault.service.InMemoryEntryRepository;
import com.stephanianev.vault.service.KeySession;
import com.stephanianev.vault.service.PasswordGeneratorService;

/**
 * Checks that passwords stay hidden (CF2), that editing and deleting lose nothing by accident
 * (CF3), and that a damaged vault file gives a message instead of a crash (CF4). The generator
 * tests check that a generated password is saved but never printed (generator CF4), and that
 * editing asks before a generated password replaces the saved one (replace confirmation).
 *
 * <p>Uses the real services with in-memory repositories. Entries are added at one time and
 * the menu works at a later one, so the tests can tell whether a date was moved.
 */
class EntryMenuTest {

    private static final int DATA_KEY_LENGTH_BYTES = 32;

    private static final Instant ADDED_AT = Instant.parse("2026-03-01T10:00:00Z");
    private static final Instant MENU_TIME = Instant.parse("2026-04-02T11:00:00Z");

    private static final EntryDetails BANK = new EntryDetails("Bank", "https://bank.example",
            "steph", "bank-secret-1", "PIN is in the drawer", InMemoryCategoryRepository.FINANCE);
    private static final EntryDetails MAIL = new EntryDetails("Mail", "", "", "mail-secret-2",
            "", InMemoryCategoryRepository.GENERAL);

    private static final String MENU_LIST = "1";
    private static final String MENU_VIEW = "2";
    private static final String MENU_ADD = "3";
    private static final String MENU_EDIT = "4";
    private static final String MENU_DELETE = "5";
    private static final String MENU_BACK = "0";
    private static final String FIRST_ENTRY = "1";
    private static final String KEEP = "";
    /** The Enter that answers "Press Enter to continue." */
    private static final String CONTINUE = "";
    /** The Enter that answers "Generate a new password?" with "no, I type it myself". */
    private static final String TYPE_IT_MYSELF = "";
    private static final String GENERATE = "g";
    private static final String NO = "n";
    /** Answers "This replaces the saved password ..." with "yes, replace it". */
    private static final String REPLACE = "y";
    /** The Enter that answers "This replaces the saved password ..." with "keep it". */
    private static final String KEEP_SAVED = "";
    private static final String WORK_CATEGORY = "2";

    private final InMemoryEntryRepository repository = new InMemoryEntryRepository();
    private final KeySession keySession = new KeySession();
    private final EntryService earlierService = serviceAt(ADDED_AT);
    private final PasswordStrengthRules rules = new PasswordStrengthRules(Set.of());
    private final FakeConsoleIO io = new FakeConsoleIO();
    private final EntryMenu menu = new EntryMenu(new MenuConsole(io), serviceAt(MENU_TIME),
            new CategoryService(new InMemoryCategoryRepository()),
            new PasswordGeneratorService(rules, new PasswordGenerator(rules)));

    @BeforeEach
    void unlock() {
        keySession.unlock(new byte[DATA_KEY_LENGTH_BYTES]);
    }

    // CF2
    @Test
    void listShowsNoPasswords() {
        earlierService.add(BANK);
        earlierService.add(MAIL);
        io.type(MENU_LIST).type(CONTINUE).type(MENU_BACK);

        menu.run();

        String output = io.output();
        assertTrue(output.contains("Bank") && output.contains("Mail"));
        assertFalse(output.contains(BANK.password()));
        assertFalse(output.contains(MAIL.password()));
    }

    // CF2
    @Test
    void viewHidesThePasswordWhenNotRevealed() {
        earlierService.add(BANK);
        io.type(MENU_VIEW).type(FIRST_ENTRY).type(KEEP).type(MENU_BACK);

        menu.run();

        assertTrue(io.output().contains("********"));
        assertFalse(io.output().contains(BANK.password()));
    }

    // CF2
    @Test
    void revealShowsThePasswordOnceAndTheNextViewHidesItAgain() {
        earlierService.add(BANK);
        io.type(MENU_VIEW).type(FIRST_ENTRY).type("r").type(CONTINUE)
                .type(MENU_VIEW).type(FIRST_ENTRY).type(KEEP)
                .type(MENU_BACK);

        menu.run();

        assertEquals(1, countOccurrences(io.output(), BANK.password()));
    }

    // CF2: the revealed password must not still be on screen when the menu comes back.
    @Test
    void revealedPasswordIsClearedBeforeTheMenuComesBack() {
        earlierService.add(BANK);
        io.type(MENU_VIEW).type(FIRST_ENTRY).type("r").type(CONTINUE).type(MENU_BACK);

        menu.run();

        String output = io.output();
        int passwordAt = output.indexOf(BANK.password());
        int clearedAt = output.indexOf(FakeConsoleIO.SCREEN_CLEARED, passwordAt);
        int menuAgainAt = output.indexOf("Entries\n", passwordAt);
        assertTrue(passwordAt >= 0, "the password should have been revealed");
        assertTrue(menuAgainAt >= 0, "the menu should have come back");
        assertTrue(clearedAt >= 0 && clearedAt < menuAgainAt,
                "the screen should be cleared between the password and the menu");
    }

    // CF2: FakeConsoleIO fails the test if the password is read with echo on.
    @Test
    void addReadsThePasswordHiddenAndNeverPrintsIt() {
        io.type(MENU_ADD).type("Shop").type(KEEP).type(KEEP)
                .type(TYPE_IT_MYSELF).typeHidden("shop-secret-3")
                .type(KEEP).type(KEEP).type(CONTINUE)
                .type(MENU_BACK);

        menu.run();

        EntryDetails stored = onlyStoredEntry().details();
        assertEquals("shop-secret-3", stored.password());
        assertEquals(InMemoryCategoryRepository.GENERAL, stored.category());
        assertFalse(io.output().contains("shop-secret-3"));
        assertTrue(io.allPasswordsWiped());
    }

    // CF3
    @Test
    void editWithOnlyEnterKeepsEveryValueAndThePasswordDate() {
        VaultEntry added = earlierService.add(BANK);
        io.type(MENU_EDIT).type(FIRST_ENTRY)
                .type(KEEP).type(KEEP).type(KEEP)
                .type(TYPE_IT_MYSELF).typeHidden(KEEP)
                .type(KEEP).type(KEEP)
                .type(CONTINUE).type(MENU_BACK);

        menu.run();

        VaultEntry stored = onlyStoredEntry();
        assertEquals(BANK, stored.details());
        assertEquals(added.passwordChangedAt(), stored.passwordChangedAt());
    }

    // CF3: "-" clears an optional field; everything not typed stays.
    @Test
    void editChangesOnlyWhatIsTyped() {
        earlierService.add(BANK);
        io.type(MENU_EDIT).type(FIRST_ENTRY)
                .type("Online bank").type("-").type(KEEP).type(TYPE_IT_MYSELF).typeHidden(KEEP)
                .type(WORK_CATEGORY).type(KEEP)
                .type(CONTINUE).type(MENU_BACK);

        menu.run();

        EntryDetails expected = new EntryDetails("Online bank", "", BANK.username(),
                BANK.password(), BANK.notes(), InMemoryCategoryRepository.WORK);
        assertEquals(expected, onlyStoredEntry().details());
    }

    // CF3: after a rejected form, the values typed so far are kept as defaults.
    @Test
    void rejectedFormKeepsTheTypedValues() {
        io.type(MENU_ADD).type(KEEP).type("https://shop.example").type("me")
                .type(TYPE_IT_MYSELF).typeHidden("shop-secret-3").type(KEEP).type(KEEP)
                .type("Shop").type(KEEP).type(KEEP)
                .type(TYPE_IT_MYSELF).typeHidden(KEEP).type(KEEP).type(KEEP)
                .type(CONTINUE).type(MENU_BACK);

        menu.run();

        EntryDetails expected = new EntryDetails("Shop", "https://shop.example", "me",
                "shop-secret-3", "", InMemoryCategoryRepository.GENERAL);
        assertEquals(expected, onlyStoredEntry().details());
        assertTrue(io.output().contains("Title is required"));
    }

    // CF3
    @Test
    void deleteWithoutYKeepsTheEntry() {
        VaultEntry added = earlierService.add(BANK);
        io.type(MENU_DELETE).type(FIRST_ENTRY).type("n").type(CONTINUE)
                .type(MENU_DELETE).type(FIRST_ENTRY).type(KEEP).type(CONTINUE)
                .type(MENU_BACK);

        menu.run();

        assertEquals(Optional.of(added), repository.storedEntry(added.id()));
    }

    // CF3
    @Test
    void deleteWithYDeletesTheEntry() {
        VaultEntry added = earlierService.add(BANK);
        io.type(MENU_DELETE).type(FIRST_ENTRY).type("y").type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertEquals(Optional.empty(), repository.storedEntry(added.id()));
    }

    // CF4: run() returns normally, so the app goes back to the main menu.
    @Test
    void damagedVaultFileShowsAMessageInsteadOfCrashing() {
        earlierService.add(BANK);
        repository.simulateDamagedFile();
        io.type(MENU_LIST).type(CONTINUE);

        menu.run();

        String output = io.output();
        assertTrue(output.contains("damaged"));
        assertFalse(output.contains("Exception"));
        assertFalse(output.contains(BANK.password()));
    }

    // Generator CF4: FakeConsoleIO records everything printed, so the password would show up.
    @Test
    void generatedPasswordIsSavedButNeverPrinted() {
        io.type(MENU_ADD).type("Shop").type(KEEP).type(KEEP).type(GENERATE);
        typeGeneratorDefaults();
        io.type(KEEP).type(KEEP).type(CONTINUE).type(MENU_BACK);

        menu.run();

        String stored = onlyStoredEntry().details().password();
        assertEquals(PasswordPolicy.DEFAULT_LENGTH, stored.length());
        assertFalse(rules.isWeak(stored.toCharArray()));
        assertFalse(io.output().contains(stored));
    }

    // Generator CF4: 12 lowercase letters are weak, so the settings are asked again.
    @Test
    void rejectedGeneratorSettingsShowTheReasonAndAreAskedAgain() {
        io.type(MENU_ADD).type("Shop").type(KEEP).type(KEEP).type(GENERATE)
                .type("12").type(KEEP).type(NO).type(NO).type(NO);
        typeGeneratorDefaults();
        io.type(KEEP).type(KEEP).type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertTrue(io.output().contains("would give weak passwords"));
        String stored = onlyStoredEntry().details().password();
        assertEquals(PasswordPolicy.DEFAULT_LENGTH, stored.length());
    }

    // Replace confirmation CF1: the saved password and its date survive a declined "g".
    @Test
    void editWithGenerateButNoConfirmationKeepsTheSavedPassword() {
        VaultEntry added = earlierService.add(BANK);
        io.type(MENU_EDIT).type(FIRST_ENTRY)
                .type(KEEP).type(KEEP).type(KEEP)
                .type(GENERATE).type(KEEP_SAVED).typeHidden(KEEP)
                .type(KEEP).type(KEEP)
                .type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertTrue(io.output().contains("cannot be recovered"));
        VaultEntry stored = onlyStoredEntry();
        assertEquals(BANK, stored.details());
        assertEquals(added.passwordChangedAt(), stored.passwordChangedAt());
    }

    // Replace confirmation CF2: "y" lets the generator replace the saved password.
    @Test
    void editWithGenerateAndConfirmationSavesANewHiddenPassword() {
        earlierService.add(BANK);
        io.type(MENU_EDIT).type(FIRST_ENTRY)
                .type(KEEP).type(KEEP).type(KEEP)
                .type(GENERATE).type(REPLACE);
        typeGeneratorDefaults();
        io.type(KEEP).type(KEEP).type(CONTINUE).type(MENU_BACK);

        menu.run();

        VaultEntry stored = onlyStoredEntry();
        String password = stored.details().password();
        assertNotEquals(BANK.password(), password);
        assertEquals(PasswordPolicy.DEFAULT_LENGTH, password.length());
        assertEquals(MENU_TIME, stored.passwordChangedAt());
        assertFalse(io.output().contains(password));
    }

    /** Enter for the length and for each of the four character sets. */
    private void typeGeneratorDefaults() {
        io.type(KEEP).type(KEEP).type(KEEP).type(KEEP).type(KEEP);
    }

    private EntryService serviceAt(Instant time) {
        return new EntryService(repository, keySession, Clock.fixed(time, ZoneOffset.UTC));
    }

    private VaultEntry onlyStoredEntry() {
        List<VaultEntry> entries = earlierService.findAll();
        assertEquals(1, entries.size());
        return entries.get(0);
    }

    private static int countOccurrences(String text, String part) {
        int count = 0;
        int index = text.indexOf(part);
        while (index >= 0) {
            count++;
            index = text.indexOf(part, index + 1);
        }
        return count;
    }
}
