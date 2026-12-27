package com.stephanianev.vault.ui;

/**
 * Thrown when the user leaves the entry form with Esc. {@link EntryMenu} catches it and shows
 * its menu again. The form saves nothing itself, so nothing has to be undone.
 */
class FormCancelledException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    FormCancelledException() {
        super("The form was left without saving");
    }
}
