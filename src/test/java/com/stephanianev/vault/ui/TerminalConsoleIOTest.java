package com.stephanianev.vault.ui;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Checks that passwords are never read without a real terminal (CF1).
 *
 * <p>That the typed password stays hidden in a real terminal is checked by hand, because
 * it needs a person at a keyboard.
 */
class TerminalConsoleIOTest {

    @Test
    void refusesToStartWithoutATerminal() {
        // System.console() returns null when the app has no terminal.
        IllegalStateException error =
                assertThrows(IllegalStateException.class, () -> new TerminalConsoleIO(null));

        assertTrue(error.getMessage().contains("real terminal"),
                "the message should tell the user to start the app from a real terminal");
    }
}
