package com.stephanianev.vault.domain.audit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The single place that defines what counts as a weak password.
 *
 * <p>A password is weak if it is too short, repeats only a few characters, consists only of
 * digits, is of medium length and uses too few kinds of characters, or is a well-known
 * password. A long passphrase in lowercase letters is fine.
 *
 * <p>These rules catch obviously weak passwords, not every guessable one: for example,
 * "passwordpassword1" is accepted.
 */
public class PasswordStrengthRules {

    /** Anything shorter is always weak. */
    public static final int MIN_LENGTH = 12;

    // The limits below are package-private so that Weakness can name them in its texts.

    /** Fewer different characters are weak at any length, for example "1111111111111111". */
    static final int MIN_DIFFERENT_CHARACTERS = 6;

    /** From this length on, the number of character classes no longer matters. */
    static final int LONG_PASSWORD_LENGTH = 16;

    /** How many of the four character classes a password of medium length needs. */
    static final int MIN_CHARACTER_CLASSES = 3;

    /** In lowercase, so letter case is ignored when comparing. */
    private final Set<String> commonPasswords;

    /**
     * @param commonPasswords the well-known passwords to reject, in any letter case
     */
    public PasswordStrengthRules(Set<String> commonPasswords) {
        Set<String> lowercasePasswords = new HashSet<>();
        for (String password : commonPasswords) {
            lowercasePasswords.add(password.toLowerCase(Locale.ROOT));
        }
        this.commonPasswords = lowercasePasswords;
    }

    /**
     * Decides whether a password is weak.
     *
     * <p>It takes a {@code char[]} so that checking the master password does not create a
     * {@code String} copy of it, which Java could not wipe from memory.
     *
     * @param password the password to check; it is not changed
     * @return true if the password is weak
     */
    public boolean isWeak(char[] password) {
        return !findWeaknesses(password).isEmpty();
    }

    /**
     * Lists every rule the password breaks, so the user can be told exactly why it is weak.
     *
     * <p>The rule about kinds of characters is only named for passwords of medium length
     * (12 to 15 characters). A shorter password is already named as too short, and a second
     * rule about its length would only confuse.
     *
     * @param password the password to check; it is not changed
     * @return the broken rules in a fixed order, or an empty list if the password is not weak
     */
    public List<Weakness> findWeaknesses(char[] password) {
        List<Weakness> weaknesses = new ArrayList<>();
        boolean tooShort = password.length < MIN_LENGTH;
        if (tooShort) {
            weaknesses.add(Weakness.TOO_SHORT);
        }
        if (countDifferentCharacters(password) < MIN_DIFFERENT_CHARACTERS) {
            weaknesses.add(Weakness.TOO_FEW_DIFFERENT_CHARACTERS);
        }
        if (hasOnlyDigits(password)) {
            weaknesses.add(Weakness.ONLY_DIGITS);
        }
        boolean mediumLength = !tooShort && password.length < LONG_PASSWORD_LENGTH;
        if (mediumLength && countCharacterClasses(password) < MIN_CHARACTER_CLASSES) {
            weaknesses.add(Weakness.TOO_FEW_KINDS_OF_CHARACTERS);
        }
        if (isCommon(password)) {
            weaknesses.add(Weakness.COMMON);
        }
        return weaknesses;
    }

    /** Ignores letter case, so "AaAa" has one different character. */
    private int countDifferentCharacters(char[] password) {
        Set<Character> differentCharacters = new HashSet<>();
        for (char character : password) {
            differentCharacters.add(Character.toLowerCase(character));
        }
        return differentCharacters.size();
    }

    /** An empty password has no digits, so it is not "only digits". */
    private boolean hasOnlyDigits(char[] password) {
        if (password.length == 0) {
            return false;
        }
        for (char character : password) {
            if (!Character.isDigit(character)) {
                return false;
            }
        }
        return true;
    }

    /** Counts which of these appear: lowercase letters, uppercase letters, digits, symbols. */
    private int countCharacterClasses(char[] password) {
        boolean hasLowercase = false;
        boolean hasUppercase = false;
        boolean hasDigit = false;
        boolean hasSymbol = false;
        for (char character : password) {
            if (Character.isLowerCase(character)) {
                hasLowercase = true;
            } else if (Character.isUpperCase(character)) {
                hasUppercase = true;
            } else if (Character.isDigit(character)) {
                hasDigit = true;
            } else {
                hasSymbol = true;
            }
        }

        int classes = 0;
        for (boolean isPresent : new boolean[] {hasLowercase, hasUppercase, hasDigit, hasSymbol}) {
            if (isPresent) {
                classes++;
            }
        }
        return classes;
    }

    /**
     * Compares with every common password in turn. A lookup with {@code contains} would be
     * faster, but it needs the password as a {@code String} (see {@link #isWeak}).
     */
    private boolean isCommon(char[] password) {
        for (String commonPassword : commonPasswords) {
            if (equalsIgnoringCase(password, commonPassword)) {
                return true;
            }
        }
        return false;
    }

    private boolean equalsIgnoringCase(char[] password, String lowercasePassword) {
        if (password.length != lowercasePassword.length()) {
            return false;
        }
        for (int i = 0; i < password.length; i++) {
            if (Character.toLowerCase(password[i]) != lowercasePassword.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
