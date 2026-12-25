package com.stephanianev.vault.domain.audit;

/**
 * A kind of piece that makes a password easier to guess than random characters would.
 * {@link PasswordStrengthEstimator} looks for them.
 */
public enum PredictablePiece {

    COMMON_WORD("contains a common word"),
    REPEATED_CHARACTER("repeats a character"),
    REPEATED_PART("repeats a part of itself"),
    SEQUENCE("contains a sequence such as abcd or 4321"),
    KEYBOARD_ROW("contains neighbouring keys such as qwerty"),
    YEAR("contains a year");

    private final String description;

    PredictablePiece(String description) {
        this.description = description;
    }

    /**
     * @return the kind of piece in words, for example "contains a year"; it never contains
     *         a part of the password
     */
    public String description() {
        return description;
    }
}
