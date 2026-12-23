package com.stephanianev.vault.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.AuditScorer;
import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.generator.PasswordGenerator;
import com.stephanianev.vault.infrastructure.AesGcmCryptoService;
import com.stephanianev.vault.infrastructure.Pbkdf2KeyDerivation;
import com.stephanianev.vault.service.AuditService;
import com.stephanianev.vault.service.CategoryService;
import com.stephanianev.vault.service.EntryService;
import com.stephanianev.vault.service.InMemoryCategoryRepository;
import com.stephanianev.vault.service.InMemoryEntryRepository;
import com.stephanianev.vault.service.InMemoryVaultMetaRepository;
import com.stephanianev.vault.service.KeySession;
import com.stephanianev.vault.service.PasswordGeneratorService;
import com.stephanianev.vault.service.VaultService;

/**
 * Checks that leaving the app, by Exit or by Ctrl+D, clears the screen before the goodbye
 * line and locks the vault (CF2), so nothing from the session is left on screen.
 *
 * <p>Uses the real services with in-memory repositories. The audit and the generator are
 * never run here; the audit gets no checks.
 */
class ConsoleAppTest {

    private static final String PASSWORD = "correct horse battery staple";
    private static final String MENU_EXIT = "0";
    private static final String GOODBYE = "The vault is locked. Goodbye.";

    private final KeySession keySession = new KeySession();
    private final PasswordStrengthRules rules = new PasswordStrengthRules(Set.of());
    private final VaultService vaultService = new VaultService(new InMemoryVaultMetaRepository(),
            new Pbkdf2KeyDerivation(), new AesGcmCryptoService(), rules, keySession);
    private final EntryService entryService =
            new EntryService(new InMemoryEntryRepository(), keySession, Clock.systemUTC());
    private final ConsoleApp app = new ConsoleApp(vaultService, entryService,
            new CategoryService(new InMemoryCategoryRepository()),
            new AuditService(entryService, List.of(), new AuditScorer(), Clock.systemUTC()),
            new PasswordGeneratorService(rules, new PasswordGenerator(rules)));
    private final FakeConsoleIO io = new FakeConsoleIO();

    @BeforeEach
    void createLockedVault() {
        vaultService.create(PASSWORD.toCharArray());
        vaultService.lock();
    }

    // CF2
    @Test
    void exitClearsTheScreenBeforeTheGoodbye() {
        io.typeHidden(PASSWORD).type(MENU_EXIT);

        app.run(io);

        assertTrue(io.output().endsWith(FakeConsoleIO.SCREEN_CLEARED + "\n" + GOODBYE + "\n"));
        assertFalse(vaultService.isUnlocked());
    }

    // CF2: the answers end at the main menu, as if the user pressed Ctrl+D there.
    @Test
    void ctrlDClearsTheScreenBeforeTheGoodbye() {
        io.typeHidden(PASSWORD);

        app.run(io);

        String output = io.output();
        assertTrue(output.contains("Main menu"), "the main menu should have been shown");
        assertTrue(output.endsWith(FakeConsoleIO.SCREEN_CLEARED + "\n" + GOODBYE + "\n"));
        assertFalse(vaultService.isUnlocked());
    }
}
