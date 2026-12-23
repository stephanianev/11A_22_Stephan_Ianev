package com.stephanianev.vault.domain.generator;

/**
 * The four kinds of characters a generated password can be made of. They match the four
 * character classes of {@link com.stephanianev.vault.domain.audit.PasswordStrengthRules}, so
 * a password with one character from each chosen set has exactly that many classes.
 */
public enum CharacterSet {

    LOWERCASE("abcdefghijklmnopqrstuvwxyz"),

    UPPERCASE("ABCDEFGHIJKLMNOPQRSTUVWXYZ"),

    DIGITS("0123456789"),

    /**
     * All ASCII punctuation except the quote marks ({@code "} and {@code '}), the backslash
     * and the backtick, which some websites and command lines handle badly.
     */
    SYMBOLS("!#$%&()*+,-./:;<=>?@[]^_{|}~");

    private final String characters;

    CharacterSet(String characters) {
        this.characters = characters;
    }

    /** @return every character of this set, each once */
    public String characters() {
        return characters;
    }
}
