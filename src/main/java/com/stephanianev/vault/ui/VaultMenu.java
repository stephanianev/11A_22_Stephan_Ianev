package com.stephanianev.vault.ui;

import java.util.Arrays;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.exception.WrongMasterPasswordException;
import com.stephanianev.vault.service.VaultService;

/**
 * Asks for the master password to create or unlock the vault, and locks it.
 */
class VaultMenu {

    private static final String[] NO_RECOVERY_WARNING = {
        "Choose a master password for your new vault.",
        "It cannot be recovered: if you forget it, everything in the vault is lost.",
    };

    private static final String PASSWORDS_DIFFER = "The two passwords differ. Please try again.";

    private static final String TOO_WEAK = "This master password is too weak. Use at least "
            + PasswordStrengthRules.MIN_LENGTH + " characters that are not easy to guess, "
            + "for example several random words.";

    private static final String WRONG_PASSWORD =
            "Wrong master password. Try again, or press Ctrl+D to quit.";

    private final MenuConsole console;
    private final VaultService vaultService;

    VaultMenu(MenuConsole console, VaultService vaultService) {
        this.console = console;
        this.vaultService = vaultService;
    }

    /**
     * Asks for a new master password until a vault has been created. The vault is then
     * unlocked.
     *
     * @throws InputEndedException if the input ends first; no vault is created then
     */
    void create() {
        for (String line : NO_RECOVERY_WARNING) {
            console.println(line);
        }
        boolean created = false;
        while (!created) {
            created = tryToCreate();
        }
        console.println("Your vault has been created and is unlocked.");
        console.waitForEnter();
    }

    /**
     * Asks for the master password until the vault is unlocked. Success prints nothing: the
     * main menu follows on a cleared screen, which shows that it worked.
     *
     * <p>There is no limit on the number of attempts. Each attempt runs the slow key
     * derivation (about 600,000 PBKDF2 rounds), which already makes guessing by hand
     * pointless. A limit inside the app would not stop someone who has copied the vault file,
     * because they can try passwords on the file with their own program.
     *
     * @throws InputEndedException if the input ends first
     */
    void unlock() {
        while (!vaultService.isUnlocked()) {
            char[] password = console.readPassword("Master password: ");
            try {
                vaultService.unlock(password);
            } catch (WrongMasterPasswordException e) {
                console.println(WRONG_PASSWORD);
            }
        }
    }

    void lock() {
        vaultService.lock();
        console.println("The vault is locked.");
    }

    /**
     * Asks for the new password and, if it is strong enough, asks for it again. Creates the
     * vault if both match.
     *
     * @return true if the vault was created
     */
    private boolean tryToCreate() {
        char[] password = console.readPassword("New master password: ");
        char[] repeated = null;
        try {
            // Nothing shows while typing, so the user would not know that an arrow key has
            // become part of the password, and could not unlock the vault later.
            if (MenuConsole.containsSpecialKey(password)) {
                console.println(MenuConsole.SPECIAL_KEY_USED);
                return false;
            }
            // Checked before the second prompt, so a weak password does not have to be
            // typed twice before the user learns it is not accepted.
            if (vaultService.isWeakMasterPassword(password)) {
                console.println(TOO_WEAK);
                return false;
            }
            repeated = console.readPassword("Type it again: ");
            if (!Arrays.equals(password, repeated)) {
                console.println(PASSWORDS_DIFFER);
                return false;
            }
            vaultService.create(password);
            return true;
        } catch (IllegalArgumentException weakPassword) {
            console.println(TOO_WEAK);
            return false;
        } finally {
            // Runs on every way out, Ctrl+D included. VaultService.create wipes the password
            // too, but it never sees the repeated copy.
            Arrays.fill(password, '\0');
            if (repeated != null) {
                Arrays.fill(repeated, '\0');
            }
        }
    }
}
