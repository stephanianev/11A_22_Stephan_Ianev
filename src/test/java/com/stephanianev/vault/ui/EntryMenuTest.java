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
 * editing asks before a generated password replaces the saved one (replace confirmation). The
 * Esc tests check that leaving the form saves nothing (entry screens CF2). The notes tests check
 * that notes are saved completely or the user is told (review fixes CF1 and CF2).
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

    private static final String MENU_VIEW = "1";
    private static final String MENU_ADD = "2";
    private static final String MENU_EDIT = "3";
    private static final String MENU_DELETE = "4";
    private static final String MENU_BACK = "0";
    private static final String FIRST_ENTRY = "1";
    private static final String KEEP = "";
    /** The Enter that answers "Press Enter to continue." */
    private static final String CONTINUE = "";
    /** The Enter that leaves the list or the details of an entry. */
    private static final String GO_BACK = "";
    private static final String REVEAL_OR_HIDE = "r";
    /** What the app reads when the user presses Esc, then Enter. */
    private static final String ESC = "\033";
    /** What the terminal sends for the left arrow key: Esc and two more characters. */
    private static final String LEFT_ARROW = "\033[D";
    /** The Enter that answers "Generate a new password?" with "no, I type it myself". */
    private static final String TYPE_IT_MYSELF = "";
    private static final String GENERATE = "g";
    private static final String NO = "n";
    /** Answers "This replaces the saved password ..." with "yes, replace it". */
    private static final String REPLACE = "y";
    /** The Enter that answers "This replaces the saved password ..." with "keep it". */
    private static final String KEEP_SAVED = "";
    private static final String WORK_CATEGORY = "2";
    private static final String END_OF_NOTES = ".";
    /** A Linux terminal drops everything after this many bytes of one line. */
    private static final int TERMINAL_LINE_LIMIT_BYTES = 4_095;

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
        io.type(MENU_VIEW).type(GO_BACK).type(MENU_BACK);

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
        io.type(MENU_VIEW).type(FIRST_ENTRY).type(GO_BACK).type(MENU_BACK);

        menu.run();

        assertTrue(io.output().contains("********"));
        assertFalse(io.output().contains(BANK.password()));
    }

    // CF2
    @Test
    void revealShowsThePasswordOnceAndTheNextViewHidesItAgain() {
        earlierService.add(BANK);
        io.type(MENU_VIEW).type(FIRST_ENTRY).type(REVEAL_OR_HIDE).type(GO_BACK)
                .type(MENU_VIEW).type(FIRST_ENTRY).type(GO_BACK)
                .type(MENU_BACK);

        menu.run();

        assertEquals(1, countOccurrences(io.output(), BANK.password()));
    }

    // CF2: the revealed password must not still be on screen when the menu comes back.
    @Test
    void revealedPasswordIsClearedBeforeTheMenuComesBack() {
        earlierService.add(BANK);
        io.type(MENU_VIEW).type(FIRST_ENTRY).type(REVEAL_OR_HIDE).type(GO_BACK)
                .type(MENU_BACK);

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

    // CF2: hiding must clear the screen, not only print the masked entry below the password.
    @Test
    void hidingTheRevealedPasswordClearsItAndShowsTheMaskAgain() {
        earlierService.add(BANK);
        io.type(MENU_VIEW).type(FIRST_ENTRY).type(REVEAL_OR_HIDE).type(REVEAL_OR_HIDE)
                .type(GO_BACK).type(MENU_BACK);

        menu.run();

        String output = io.output();
        int passwordAt = output.indexOf(BANK.password());
        assertTrue(passwordAt >= 0, "the password should have been revealed");
        int clearedAt = output.indexOf(FakeConsoleIO.SCREEN_CLEARED, passwordAt);
        int maskAgainAt = output.indexOf("********", passwordAt);
        assertTrue(clearedAt >= 0 && clearedAt < maskAgainAt,
                "the screen should be cleared before the masked entry is shown again");
        assertEquals(1, countOccurrences(output, BANK.password()));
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
        io.type(MENU_VIEW).type(CONTINUE);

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

    // Entry screens CF2. MENU_BACK is read by the menu, so the menu has come back.
    @Test
    void escWhileAddingSavesNothing() {
        io.type(MENU_ADD).type("Shop").type(ESC).type(MENU_BACK);

        menu.run();

        assertEquals(List.of(), earlierService.findAll());
    }

    // Entry screens CF2: the title typed before Esc must not be saved either.
    @Test
    void escWhileEditingKeepsTheStoredEntry() {
        VaultEntry added = earlierService.add(BANK);
        io.type(MENU_EDIT).type(FIRST_ENTRY).type("Online bank").type("half a url" + ESC)
                .type(MENU_BACK);

        menu.run();

        assertEquals(Optional.of(added), repository.storedEntry(added.id()));
    }

    // Entry screens CF2: a replaced password could not be recovered.
    @Test
    void escAtTheHiddenPasswordKeepsTheSavedPasswordAndWipesTheTypedOne() {
        VaultEntry added = earlierService.add(BANK);
        io.type(MENU_EDIT).type(FIRST_ENTRY).type(KEEP).type(KEEP).type(KEEP)
                .type(TYPE_IT_MYSELF).typeHidden("half-a-secret" + ESC)
                .type(MENU_BACK);

        menu.run();

        assertEquals(Optional.of(added), repository.storedEntry(added.id()));
        assertTrue(io.allPasswordsWiped());
    }

    // Entry screens CF2: the category and the generator read their answers in their own way.
    @Test
    void escAtTheCategoryAndInTheGeneratorAlsoLeavesTheForm() {
        io.type(MENU_ADD).type("Shop").type(KEEP).type(KEEP)
                .type(TYPE_IT_MYSELF).typeHidden("shop-secret-3").type(ESC)
                .type(MENU_ADD).type("Shop").type(KEEP).type(KEEP).type(GENERATE).type(ESC)
                .type(MENU_ADD).type("Shop").type(KEEP).type(KEEP).type(GENERATE)
                .type(KEEP).type(ESC)
                .type(MENU_BACK);

        menu.run();

        assertEquals(List.of(), earlierService.findAll());
    }

    // Entry screens CF2: in a Windows console Esc and Enter arrive as a plain Enter, so a user who
    // followed the hint at the last question would save the form instead of leaving it.
    @Test
    void formDoesNotOfferEscOnWindows() {
        String realOsName = System.getProperty("os.name");
        System.setProperty("os.name", "Windows 11");
        try {
            io.type(MENU_ADD).type("Shop").type(ESC).type(MENU_BACK);

            menu.run();
        } finally {
            System.setProperty("os.name", realOsName);
        }

        assertTrue(io.output().contains("Title: "), "the form should have been shown");
        assertFalse(io.output().contains("Esc"));
    }

    // Entry screens CF2: an arrow key starts with the Esc character too. It must neither leave
    // the form nor be saved unseen in the password.
    @Test
    void arrowKeyInThePasswordIsNotSavedAndThePasswordIsAskedAgain() {
        io.type(MENU_ADD).type("Shop").type(KEEP).type(KEEP)
                .type(TYPE_IT_MYSELF).typeHidden("shop" + LEFT_ARROW + "-secret")
                .typeHidden("shop-secret-3")
                .type(KEEP).type(KEEP).type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertEquals("shop-secret-3", onlyStoredEntry().details().password());
        assertTrue(io.allPasswordsWiped());
    }

    // Review fixes CF1: an empty line inside pasted notes must not end them.
    @Test
    void notesWithSeveralLinesAreSavedCompletely() {
        typeNewEntryUpToTheNotes();
        io.type("Recovery codes:").type("").type("1111-aaaa").type("-").type("  2222-bbbb")
                .type(END_OF_NOTES).type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertEquals("Recovery codes:\n\n1111-aaaa\n-\n  2222-bbbb",
                onlyStoredEntry().details().notes());
    }

    // Review fixes CF1: 2,048 Cyrillic letters are 4,096 bytes, so the terminal cuts the line.
    @Test
    void notesCutOffByTheTerminalAreAskedAgain() {
        typeNewEntryUpToTheNotes();
        io.type("б".repeat(2_048)).type("more").type(END_OF_NOTES)
                .type("short notes").type(END_OF_NOTES).type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertTrue(io.output().contains("too long for the terminal"));
        assertEquals("short notes", onlyStoredEntry().details().notes());
    }

    // Review fixes CF1, the boundary: one byte under the limit was certainly not cut.
    @Test
    void longestLineThatIsCertainlyCompleteIsSaved() {
        String cyrillic = "б".repeat(2_000);
        String longestLine = cyrillic + "x".repeat(TERMINAL_LINE_LIMIT_BYTES - 1 - 4_000);
        typeNewEntryUpToTheNotes();
        io.type(longestLine).type(END_OF_NOTES).type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertEquals(longestLine, onlyStoredEntry().details().notes());
    }

    // Review fixes CF2. Enter is covered by editWithOnlyEnterKeepsEveryValueAndThePasswordDate.
    @Test
    void onlyADotKeepsTheCurrentNotes() {
        earlierService.add(BANK);
        typeEditUpToTheNotes();
        io.type(END_OF_NOTES).type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertEquals(BANK.notes(), onlyStoredEntry().details().notes());
    }

    // Review fixes CF2
    @Test
    void dashClearsTheCurrentNotes() {
        earlierService.add(BANK);
        typeEditUpToTheNotes();
        io.type("-").type(CONTINUE).type(MENU_BACK);

        menu.run();

        assertEquals("", onlyStoredEntry().details().notes());
    }

    // Review fixes CF2: leaving in the middle of the notes keeps the old ones.
    @Test
    void escInALaterLineOfTheNotesSavesNothing() {
        VaultEntry added = earlierService.add(BANK);
        typeEditUpToTheNotes();
        io.type("new notes").type(ESC).type(MENU_BACK);

        menu.run();

        assertEquals(Optional.of(added), repository.storedEntry(added.id()));
    }

    private void typeNewEntryUpToTheNotes() {
        io.type(MENU_ADD).type("Shop").type(KEEP).type(KEEP)
                .type(TYPE_IT_MYSELF).typeHidden("shop-secret-3").type(KEEP);
    }

    private void typeEditUpToTheNotes() {
        io.type(MENU_EDIT).type(FIRST_ENTRY).type(KEEP).type(KEEP).type(KEEP)
                .type(TYPE_IT_MYSELF).typeHidden(KEEP).type(KEEP);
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
