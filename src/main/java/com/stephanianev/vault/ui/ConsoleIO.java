package com.stephanianev.vault.ui;

/**
 * Reads what the user types and prints lines for them.
 *
 * <p>Every console menu talks to the user only through this interface. The real app uses
 * {@link TerminalConsoleIO}. It is an interface so that menu tests can use a fake that
 * returns prepared answers, because {@link java.io.Console} itself cannot be created or
 * replaced in a test.
 */
public interface ConsoleIO {

    /**
     * Shows a prompt and reads one line of normal, visible input.
     *
     * @param prompt the text shown before the cursor, printed exactly as given
     * @return the line without its line break, or {@code null} if the input has ended
     *         (the user pressed Ctrl+D)
     */
    String readLine(String prompt);

    /**
     * Shows a prompt and reads one line with echo turned off, so the typed characters
     * never appear on screen.
     *
     * <p>The result is a {@code char[]} and not a {@code String} so it can be overwritten
     * once it has been used. Overwriting it (for example with {@code Arrays.fill}) is the
     * caller's job.
     *
     * @param prompt the text shown before the cursor, printed exactly as given
     * @return the typed characters without the line break, or {@code null} if the input
     *         has ended (the user pressed Ctrl+D)
     */
    char[] readPassword(String prompt);

    /**
     * Prints one line of text.
     *
     * @param text the text to print, printed exactly as given
     */
    void println(String text);

    /**
     * Clears the screen and, where the terminal allows it, its scrollback, and moves the
     * cursor to the top left. Used so that menu output, revealed passwords included, does not
     * stay on screen once the user has moved on.
     */
    void clearScreen();
}
