package com.stephanianev.vault.ui;

import java.util.Arrays;

/**
 * The console of the entry form. It works like {@link MenuConsole}, but Esc followed by Enter
 * at any question leaves the form with a {@link FormCancelledException}. Checking it here
 * means that no question of the form can forget it.
 *
 * <p>Why Esc needs Enter, and why the alternatives were not used:
 * <ul>
 *   <li>Esc alone: the terminal collects a whole line and hands it to the app only after
 *       Enter, so the app cannot see Esc earlier. Reading single keys would need an extra
 *       library and a new way of reading hidden passwords.
 *   <li>Ctrl+D: it needs no Enter on an empty line, but after half an answer it hands over
 *       that half as if Enter was pressed. At the last question that would save the form
 *       instead of leaving it.
 *   <li>A typed word such as "exit": it could not be told apart from a real title, note or
 *       password with the same text.
 * </ul>
 *
 * <p>Esc does not work in a Windows console. Windows itself uses Esc to clear the typed line and
 * passes on only the Enter, which means "keep the value". The app cannot notice this, so the
 * form must not offer Esc there; see {@link #escReachesTheApp()}. WSL counts as Linux.
 */
class FormConsole extends MenuConsole {

    /** The character the terminal sends for the Esc key. */
    private static final char ESC = '\033';

    private static final String SPECIAL_KEY_USED = "Esc, arrow and other special keys cannot be "
            + "part of an answer. Please type it again.";

    /** @param console the console whose terminal the form uses too */
    FormConsole(MenuConsole console) {
        super(console);
    }

    /** @return false on Windows, where Esc followed by Enter arrives as a plain Enter */
    static boolean escReachesTheApp() {
        return !System.getProperty("os.name").startsWith("Windows");
    }

    /**
     * {@inheritDoc}
     *
     * @throws FormCancelledException if the user pressed Esc, then Enter
     */
    @Override
    String readLine(String prompt) {
        while (true) {
            String answer = super.readLine(prompt);
            if (!hasSpecialKey(answer.toCharArray())) {
                return answer;
            }
            println(SPECIAL_KEY_USED);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws FormCancelledException if the user pressed Esc, then Enter
     */
    @Override
    char[] readPassword(String prompt) {
        while (true) {
            char[] password = super.readPassword(prompt);
            boolean usable = false;
            try {
                usable = !hasSpecialKey(password);
            } finally {
                // Also runs when Esc leaves the form, so the typed characters never stay.
                if (!usable) {
                    Arrays.fill(password, '\0');
                }
            }
            if (usable) {
                return password;
            }
            println(SPECIAL_KEY_USED);
        }
    }

    /**
     * Looks for the Esc character. At the end of the answer it is the Esc key. Anywhere else it
     * is usually an arrow key, which the terminal sends as Esc and more characters, for example
     * Esc [ D for "left". Pressing one by mistake should not throw away the whole form, but it
     * must not end up unseen in a password either, so the question is asked again.
     *
     * @return true if the answer contains a special key and has to be typed again
     * @throws FormCancelledException if the answer ends with Esc
     */
    private boolean hasSpecialKey(char[] answer) {
        if (answer.length > 0 && answer[answer.length - 1] == ESC) {
            throw new FormCancelledException();
        }
        for (char character : answer) {
            if (character == ESC) {
                return true;
            }
        }
        return false;
    }
}
