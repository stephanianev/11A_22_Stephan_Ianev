package com.stephanianev.vault.ui;

import org.springframework.stereotype.Component;

import com.stephanianev.vault.service.AuditService;
import com.stephanianev.vault.service.CategoryService;
import com.stephanianev.vault.service.EntryService;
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

    private final VaultService vaultService;
    private final EntryService entryService;
    private final CategoryService categoryService;
    private final AuditService auditService;

    public ConsoleApp(VaultService vaultService, EntryService entryService,
            CategoryService categoryService, AuditService auditService) {
        this.vaultService = vaultService;
        this.entryService = entryService;
        this.categoryService = categoryService;
        this.auditService = auditService;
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
        EntryMenu entryMenu = new EntryMenu(console, entryService, categoryService);
        AuditMenu auditMenu = new AuditMenu(console, auditService);
        try {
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
        } catch (InputEndedException e) {
            // Ctrl+D leaves the cursor at the end of the prompt, so start a new line before
            // the goodbye message.
            console.println("");
        } finally {
            vaultService.lock();
        }
        console.println("The vault is locked. Goodbye.");
    }

    /**
     * Shows the main menu and carries out one choice.
     *
     * @return true if the user chose to exit
     */
    private boolean runMainMenuOnce(MenuConsole console, VaultMenu vaultMenu,
            EntryMenu entryMenu, AuditMenu auditMenu) {
        console.println("");
        console.println("Main menu");
        console.println("  " + ENTRIES + "  Entries");
        console.println("  " + AUDIT + "  Health audit");
        console.println("  " + LOCK + "  Lock the vault");
        console.println("  " + EXIT + "  Exit");
        String choice = console.readLine("Choice: ").strip();

        switch (choice) {
            case ENTRIES -> entryMenu.run();
            case AUDIT -> auditMenu.run();
            case LOCK -> vaultMenu.lock();
            case EXIT -> {
                return true;
            }
            default -> console.println("Please type one of the numbers shown.");
        }
        return false;
    }
}
