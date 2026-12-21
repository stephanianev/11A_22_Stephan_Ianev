package com.stephanianev.vault.ui;

/**
 * Thrown when the input ends, normally because the user pressed Ctrl+D. {@link ConsoleApp}
 * catches it and closes the app as if the user had chosen Exit.
 */
class InputEndedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    InputEndedException() {
        super("The input has ended");
    }
}
