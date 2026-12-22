package com.stephanianev.vault.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Stands in for the terminal in menu tests. It returns prepared answers in order and records
 * everything the user would see.
 *
 * <p>Each answer is marked as visible or hidden. Reading an answer the wrong way fails the
 * test at once, so a password read with echo on cannot go unnoticed. Visible answers are
 * copied into the output, as a terminal shows them; hidden ones are not.
 *
 * <p>When the answers run out, the next read returns {@code null}, as if the user pressed
 * Ctrl+D.
 */
class FakeConsoleIO implements ConsoleIO {

    /** Written to the output where the screen is cleared, so tests can see where it was. */
    static final String SCREEN_CLEARED = "[screen cleared]";

    private record Answer(String text, boolean hidden) {
    }

    private final Deque<Answer> answers = new ArrayDeque<>();
    private final StringBuilder output = new StringBuilder();
    private final List<char[]> passwordsHandedOut = new ArrayList<>();

    /** Adds an answer typed with echo on. */
    FakeConsoleIO type(String line) {
        answers.add(new Answer(line, false));
        return this;
    }

    /** Adds an answer typed with echo off. */
    FakeConsoleIO typeHidden(String password) {
        answers.add(new Answer(password, true));
        return this;
    }

    @Override
    public String readLine(String prompt) {
        output.append(prompt);
        Answer answer = answers.poll();
        if (answer == null) {
            return null;
        }
        if (answer.hidden()) {
            throw new AssertionError("A hidden answer was read with echo on, at: " + prompt);
        }
        output.append(answer.text()).append('\n');
        return answer.text();
    }

    @Override
    public char[] readPassword(String prompt) {
        output.append(prompt).append('\n');
        Answer answer = answers.poll();
        if (answer == null) {
            return null;
        }
        if (!answer.hidden()) {
            throw new AssertionError("A visible answer was read with echo off, at: " + prompt);
        }
        char[] password = answer.text().toCharArray();
        passwordsHandedOut.add(password);
        return password;
    }

    @Override
    public void println(String text) {
        output.append(text).append('\n');
    }

    @Override
    public void clearScreen() {
        output.append(SCREEN_CLEARED).append('\n');
    }

    /**
     * Everything printed so far, prompts and visible answers included. Unlike a real screen,
     * clearing does not remove anything; it adds {@link #SCREEN_CLEARED} instead.
     */
    String output() {
        return output.toString();
    }

    /** True if every array returned by {@link #readPassword} has been overwritten. */
    boolean allPasswordsWiped() {
        for (char[] password : passwordsHandedOut) {
            for (char character : password) {
                if (character != '\0') {
                    return false;
                }
            }
        }
        return true;
    }
}
