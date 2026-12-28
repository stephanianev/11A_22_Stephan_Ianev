package com.stephanianev.vault.ui;

import java.util.Optional;
import java.util.Set;

/**
 * The menus' way to read and print. It wraps a {@link ConsoleIO} and turns the end of the
 * input (Ctrl+D) into an {@link InputEndedException}.
 *
 * <p>{@link ConsoleIO} reports the end of the input as {@code null}. Checking for that after
 * every prompt in every menu would be easy to forget, and a forgotten check would crash with
 * a {@code NullPointerException} somewhere later. Here it is checked in one place.
 */
class MenuConsole {

    /** Shown by every menu that reads entries when one cannot be decrypted. */
    static final String DAMAGED_VAULT_FILE = "An entry could not be decrypted: the vault file "
            + "is damaged or was changed outside the app. Restore it from a backup.";

    /** Shown when an answer contains the Esc character. */
    static final String SPECIAL_KEY_USED = "Esc, arrow and other special keys cannot be "
            + "part of an answer. Please type it again.";

    /** The character the terminal sends for the Esc key. */
    static final char ESC = '\033';

    private final ConsoleIO io;

    MenuConsole(ConsoleIO io) {
        this.io = io;
    }

    /** Uses the same terminal as {@code other}; needed by {@link FormConsole}. */
    MenuConsole(MenuConsole other) {
        this(other.io);
    }

    /**
     * Reads one line of visible input.
     *
     * @param prompt the text shown before the cursor
     * @return the line, never {@code null}
     * @throws InputEndedException if the input has ended
     */
    String readLine(String prompt) {
        String line = io.readLine(prompt);
        if (line == null) {
            throw new InputEndedException();
        }
        return line;
    }

    /**
     * Reads one line with echo turned off. Overwriting the result once it has been used is
     * the caller's job.
     *
     * @param prompt the text shown before the cursor
     * @return the typed characters, never {@code null}
     * @throws InputEndedException if the input has ended
     */
    char[] readPassword(String prompt) {
        char[] password = io.readPassword(prompt);
        if (password == null) {
            throw new InputEndedException();
        }
        return password;
    }

    /**
     * Reads a number from 1 to {@code max}, for example the number of an entry in a list.
     * Asks again until the answer is such a number or empty.
     *
     * @param prompt the text shown before the cursor
     * @param max    the highest number allowed
     * @return the number, or empty if the user just pressed Enter
     * @throws InputEndedException if the input has ended
     */
    Optional<Integer> readNumber(String prompt, int max) {
        while (true) {
            String answer = readLine(prompt).strip();
            if (answer.isEmpty()) {
                return Optional.empty();
            }
            // At most 9 digits always fits in an int, so parseInt cannot fail here.
            if (answer.matches("\\d{1,9}")) {
                int number = Integer.parseInt(answer);
                if (number >= 1 && number <= max) {
                    return Optional.of(number);
                }
            }
            println("Please type a number from 1 to " + max + ", or just press Enter.");
        }
    }

    /**
     * Reads a menu choice. Asks again, on the same screen, until the answer is one of
     * {@code choices}, so the message about a wrong choice is not wiped by a redrawn menu.
     *
     * @param choices the answers the menu accepts
     * @return the chosen answer, without spaces around it
     * @throws InputEndedException if the input has ended
     */
    String readChoice(Set<String> choices) {
        while (true) {
            String answer = readLine("Choice: ").strip();
            if (choices.contains(answer)) {
                return answer;
            }
            println("Please type one of the numbers shown.");
        }
    }

    /**
     * Waits until the user presses Enter, so what was just printed stays readable until the
     * user moves on.
     *
     * @throws InputEndedException if the input has ended
     */
    void waitForEnter() {
        println("");
        readLine("Press Enter to continue.");
    }

    /**
     * Looks for the Esc character. Arrow and other special keys contain it too: the terminal
     * sends them as Esc and more characters, for example Esc [ D for "left".
     *
     * @return true if Esc or another special key was pressed while typing the answer
     */
    static boolean containsSpecialKey(char[] answer) {
        for (char character : answer) {
            if (character == ESC) {
                return true;
            }
        }
        return false;
    }

    void clearScreen() {
        io.clearScreen();
    }

    void println(String text) {
        io.println(text);
    }
}
