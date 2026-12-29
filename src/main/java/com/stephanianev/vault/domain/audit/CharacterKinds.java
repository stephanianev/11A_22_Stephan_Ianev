package com.stephanianev.vault.domain.audit;

/**
 * Which kinds of characters a password contains: lowercase letters, uppercase letters, digits
 * and symbols. Every character that is none of the first three counts as a symbol.
 *
 * <p>{@link PasswordStrengthRules} and {@link PasswordStrengthEstimator} both use this class, so
 * they always agree about the same password.
 */
class CharacterKinds {

    private final boolean hasLowercase;
    private final boolean hasUppercase;
    private final boolean hasDigit;
    private final boolean hasSymbol;

    /**
     * Looks through the password once and remembers only which kinds it found. It keeps no
     * copy of the password, because the master password is checked with this class too.
     *
     * @param password the password to look at; it is not changed, and an empty one has no kinds
     */
    CharacterKinds(char[] password) {
        // A final field can only be set once, so the loop works with local variables.
        boolean foundLowercase = false;
        boolean foundUppercase = false;
        boolean foundDigit = false;
        boolean foundSymbol = false;
        for (char character : password) {
            if (Character.isLowerCase(character)) {
                foundLowercase = true;
            } else if (Character.isUpperCase(character)) {
                foundUppercase = true;
            } else if (Character.isDigit(character)) {
                foundDigit = true;
            } else {
                foundSymbol = true;
            }
        }
        this.hasLowercase = foundLowercase;
        this.hasUppercase = foundUppercase;
        this.hasDigit = foundDigit;
        this.hasSymbol = foundSymbol;
    }

    /** @return how many of the four kinds the password contains, from 0 to 4 */
    int count() {
        int kinds = 0;
        for (boolean isPresent : new boolean[] {hasLowercase, hasUppercase, hasDigit, hasSymbol}) {
            if (isPresent) {
                kinds++;
            }
        }
        return kinds;
    }

    /** @return true if the password contains a lowercase letter */
    boolean hasLowercase() {
        return hasLowercase;
    }

    /** @return true if the password contains an uppercase letter */
    boolean hasUppercase() {
        return hasUppercase;
    }

    /** @return true if the password contains a digit */
    boolean hasDigit() {
        return hasDigit;
    }

    /** @return true if the password contains any other character, such as "!" or a space */
    boolean hasSymbol() {
        return hasSymbol;
    }
}
