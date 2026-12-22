package com.stephanianev.vault.domain.audit;

/**
 * One rule of {@link PasswordStrengthRules} that a password breaks. A password is weak if it
 * breaks at least one.
 */
public enum Weakness {

    TOO_SHORT("shorter than " + PasswordStrengthRules.MIN_LENGTH + " characters"),

    TOO_FEW_DIFFERENT_CHARACTERS("fewer than " + PasswordStrengthRules.MIN_DIFFERENT_CHARACTERS
            + " different characters"),

    ONLY_DIGITS("only digits"),

    TOO_FEW_KINDS_OF_CHARACTERS("under " + PasswordStrengthRules.LONG_PASSWORD_LENGTH
            + " characters with fewer than " + PasswordStrengthRules.MIN_CHARACTER_CLASSES
            + " kinds of characters (lowercase, uppercase, digits, symbols)"),

    COMMON("on the list of common passwords");

    private final String description;

    Weakness(String description) {
        this.description = description;
    }

    /**
     * @return the broken rule in words, for example "shorter than 12 characters"; it never
     *         contains the password
     */
    public String description() {
        return description;
    }
}
