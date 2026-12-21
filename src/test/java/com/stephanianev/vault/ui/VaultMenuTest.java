package com.stephanianev.vault.ui;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.infrastructure.AesGcmCryptoService;
import com.stephanianev.vault.infrastructure.Pbkdf2KeyDerivation;
import com.stephanianev.vault.service.InMemoryVaultMetaRepository;
import com.stephanianev.vault.service.KeySession;
import com.stephanianev.vault.service.VaultService;

/**
 * Checks that creating a vault needs the same strong password twice (CF1), and that a wrong
 * master password gives a message and another try (CF4).
 *
 * <p>Uses the real {@link VaultService} with an in-memory repository, so the tests show
 * which password really opens the vault.
 */
class VaultMenuTest {

    private static final String PASSWORD = "correct horse battery staple";
    private static final String OTHER_PASSWORD = "another long passphrase";
    private static final String WEAK_PASSWORD = "short";

    private final VaultService vaultService = new VaultService(new InMemoryVaultMetaRepository(),
            new Pbkdf2KeyDerivation(), new AesGcmCryptoService(),
            new PasswordStrengthRules(Set.of()), new KeySession());
    private final FakeConsoleIO io = new FakeConsoleIO();
    private final VaultMenu menu = new VaultMenu(new MenuConsole(io), vaultService);

    // CF1
    @Test
    void differentPasswordsCreateNoVault() {
        io.typeHidden(PASSWORD).typeHidden(OTHER_PASSWORD);

        assertThrows(InputEndedException.class, menu::create);

        assertFalse(vaultService.vaultExists());
        assertTrue(io.output().contains("The two passwords differ"));
        assertTrue(io.allPasswordsWiped());
    }

    // CF1
    @Test
    void weakPasswordCreatesNoVault() {
        io.typeHidden(WEAK_PASSWORD).typeHidden(WEAK_PASSWORD);

        assertThrows(InputEndedException.class, menu::create);

        assertFalse(vaultService.vaultExists());
        assertTrue(io.output().contains("too weak"));
        assertTrue(io.allPasswordsWiped());
    }

    // CF1: Ctrl+D between the two prompts must still wipe the first password.
    @Test
    void inputEndingAfterTheFirstPasswordCreatesNoVault() {
        io.typeHidden(PASSWORD);

        assertThrows(InputEndedException.class, menu::create);

        assertFalse(vaultService.vaultExists());
        assertTrue(io.allPasswordsWiped());
    }

    // CF1
    @Test
    void afterAMismatchTheNextMatchingPairCreatesTheVault() {
        io.typeHidden(PASSWORD).typeHidden(OTHER_PASSWORD)
                .typeHidden(OTHER_PASSWORD).typeHidden(OTHER_PASSWORD);

        menu.create();

        assertTrue(vaultService.isUnlocked());
        vaultService.lock();
        assertDoesNotThrow(() -> vaultService.unlock(OTHER_PASSWORD.toCharArray()));
        assertTrue(io.allPasswordsWiped());
    }

    // CF4
    @Test
    void wrongMasterPasswordShowsAMessageAndAsksAgain() {
        vaultService.create(PASSWORD.toCharArray());
        vaultService.lock();
        io.typeHidden(OTHER_PASSWORD).typeHidden(PASSWORD);

        menu.unlock();

        assertTrue(vaultService.isUnlocked());
        String output = io.output();
        assertTrue(output.contains("Wrong master password"));
        assertFalse(output.contains("Exception"));
        assertFalse(output.contains(OTHER_PASSWORD));
        assertTrue(io.allPasswordsWiped());
    }
}
