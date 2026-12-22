package com.stephanianev.vault.ui;

import java.io.Console;

/**
 * Implements {@link ConsoleIO} on the JDK's {@link Console}, the only standard way to read
 * a password with echo turned off.
 *
 * <p>It works only in a real terminal. When there is none, for example in most IDE run
 * windows or with piped input, it refuses to start. It never falls back to
 * {@code System.in}, because that would show every typed password on screen.
 */
public class TerminalConsoleIO implements ConsoleIO {

    /**
     * {@link Console}'s read and print methods treat their first argument as a format
     * string, so a prompt containing {@code %} would be misread or throw. Passing the text
     * as the argument of {@code "%s"} prints it exactly as given.
     */
    private static final String AS_IS = "%s";
    private static final String AS_IS_LINE = "%s%n";

    /**
     * ANSI codes, the same ones the Linux {@code clear} command sends: ESC[H moves the cursor
     * to the top left, ESC[2J clears the screen, and ESC[3J clears the scrollback. The order
     * matters: some terminals move the cleared screen into the scrollback, so the scrollback
     * is cleared last. Terminals that do not know ESC[3J ignore it and keep their scrollback.
     */
    private static final String CLEAR_SCREEN_CODES = "\033[H\033[2J\033[3J";

    private static final String NO_TERMINAL_MESSAGE =
            "No terminal found. Start the app from a real terminal, not from an IDE's run "
                    + "window, so that passwords can be typed hidden.";

    private final Console console;

    /**
     * @param console the terminal to use, normally {@code System.console()}
     * @throws IllegalStateException if {@code console} is {@code null} or not connected to
     *                               a real terminal
     */
    public TerminalConsoleIO(Console console) {
        // The JDK's own console exists only when input and output are both a terminal, so
        // without one System.console() returns null. The isTerminal() check is a safety
        // net: a different console implementation, chosen with the jdk.console setting,
        // may return a console that is not a terminal, and reading a password from it
        // could show the password.
        if (console == null || !console.isTerminal()) {
            throw new IllegalStateException(NO_TERMINAL_MESSAGE);
        }
        this.console = console;
    }

    @Override
    public String readLine(String prompt) {
        return console.readLine(AS_IS, prompt);
    }

    @Override
    public char[] readPassword(String prompt) {
        return console.readPassword(AS_IS, prompt);
    }

    @Override
    public void println(String text) {
        console.format(AS_IS_LINE, text);
        // The JDK's console flushes in format() already, but its documentation does not
        // promise it, so the line is flushed here to make sure it appears at once.
        console.flush();
    }

    @Override
    public void clearScreen() {
        console.format(AS_IS, CLEAR_SCREEN_CODES);
        console.flush();
    }
}
