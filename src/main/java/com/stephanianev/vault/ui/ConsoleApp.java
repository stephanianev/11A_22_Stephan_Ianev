package com.stephanianev.vault.ui;

import java.util.Set;

import org.springframework.stereotype.Component;

import com.stephanianev.vault.service.AuditService;
import com.stephanianev.vault.service.CategoryService;
import com.stephanianev.vault.service.EntryService;
import com.stephanianev.vault.service.PasswordGeneratorService;
import com.stephanianev.vault.service.VaultService;

/**
 * Runs the console app: creates or unlocks the vault, then shows the main menu until the
 * user exits.
 *
 * <p>It is started by {@link com.stephanianev.vault.VaultApplication#main} and not by Spring
 * itself (as a {@code CommandLineRunner}), so tests that start Spring never open the menus.
 */
@Component
public class ConsoleApp {

    private static final String ENTRIES = "1";
    private static final String AUDIT = "2";
    private static final String LOCK = "3";
    private static final String EXIT = "0";
    private static final Set<String> CHOICES = Set.of(ENTRIES, AUDIT, LOCK, EXIT);

    private final VaultService vaultService;
    private final EntryService entryService;
    private final CategoryService categoryService;
    private final AuditService auditService;
    private final PasswordGeneratorService generatorService;

    /** Spring passes in every service the menus need. */
    public ConsoleApp(VaultService vaultService, EntryService entryService,
            CategoryService categoryService, AuditService auditService,
            PasswordGeneratorService generatorService) {
        this.vaultService = vaultService;
        this.entryService = entryService;
        this.categoryService = categoryService;
        this.auditService = auditService;
        this.generatorService = generatorService;
    }

    /**
     * Runs the app until the user exits or presses Ctrl+D. The vault is always locked when
     * this method returns.
     *
     * @param io the terminal to talk to the user through
     */
    public void run(ConsoleIO io) {
        MenuConsole console = new MenuConsole(io);
        VaultMenu vaultMenu = new VaultMenu(console, vaultService);
        EntryMenu entryMenu =
                new EntryMenu(console, entryService, categoryService, generatorService);
        AuditMenu auditMenu = new AuditMenu(console, auditService);
        try {
            console.clearScreen();
            if (!vaultService.vaultExists()) {
                vaultMenu.create();
            }
            boolean exitChosen = false;
            while (!exitChosen) {
                if (!vaultService.isUnlocked()) {
                    vaultMenu.unlock();
                }
                exitChosen = runMainMenuOnce(console, vaultMenu, entryMenu, auditMenu);
            }
            // Nothing from the session, such as a list of entries, stays on screen.
            console.clearScreen();
        } catch (InputEndedException e) {
            // Ctrl+D is a normal way to quit, so it ends like Exit.
            console.clearScreen();
        } finally {
            vaultService.lock();
        }
        console.println("The vault is locked. Goodbye.");
    }

    /**
     * Shows the main menu on a cleared screen and carries out one choice.
     *
     * @return true if the user chose to exit
     */
    private boolean runMainMenuOnce(MenuConsole console, VaultMenu vaultMenu,
            EntryMenu entryMenu, AuditMenu auditMenu) {
        console.clearScreen();
        console.println("Main menu");
        console.println("  " + ENTRIES + "  Entries");
        console.println("  " + AUDIT + "  Health audit");
        console.println("  " + LOCK + "  Lock the vault");
        console.println("  " + EXIT + "  Exit");
        String choice = console.readChoice(CHOICES);

        switch (choice) {
            case ENTRIES -> entryMenu.run();
            case AUDIT -> {
                console.clearScreen();
                auditMenu.run();
                console.waitForEnter();
            }
            case LOCK -> {
                // No wait here: the master-password prompt follows on the same screen.
                console.clearScreen();
                vaultMenu.lock();
            }
            case EXIT -> {
                return true;
            }
        }
        return false;
    }
}
