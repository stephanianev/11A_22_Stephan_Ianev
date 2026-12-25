package com.stephanianev.vault.domain.generator;

import java.security.SecureRandom;
import java.util.Arrays;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;

/**
 * Generates random passwords that follow a {@link PasswordPolicy} and never break a rule of
 * {@link PasswordStrengthRules}.
 *
 * <p>The audit also estimates how hard a password is to guess. A short random password can
 * contain a predictable piece by chance, and then still loses points there.
 */
public class PasswordGenerator {

    private final PasswordStrengthRules rules;

    /** Unpredictable, unlike {@code java.util.Random}, whose next values can be worked out. */
    private final SecureRandom random = new SecureRandom();

    /**
     * @param rules the same rules the audit uses, so a generated password never breaks one there
     */
    public PasswordGenerator(PasswordStrengthRules rules) {
        this.rules = rules;
    }

    /**
     * Generates one password.
     *
     * <p>Why the loop always ends: the policy has already passed the rules about length and
     * kinds of characters, and every draw has the policy's length and every chosen set. Only
     * the rules that depend on the drawn characters can still fail: too few different
     * characters, or a common password. Digits alone are never allowed, so every policy draws
     * from at least 26 different characters. With at least 12 drawn from at least 26,
     * both are so unlikely that the loop almost never runs a second time.
     *
     * @param policy the length and character sets to use
     * @return a password with exactly {@code policy.length()} characters, at least one from
     *         each chosen set, and none from the other sets
     */
    public String generate(PasswordPolicy policy) {
        while (true) {
            char[] candidate = draw(policy);
            try {
                if (!rules.isWeak(candidate)) {
                    return new String(candidate);
                }
            } finally {
                Arrays.fill(candidate, '\0');
            }
        }
    }

    /**
     * Draws one character from each chosen set first, so each set is sure to appear, then
     * fills the rest from all chosen sets, then shuffles. The policy is at least 12
     * characters long and there are only 4 sets, so there is always room for the first part.
     */
    private char[] draw(PasswordPolicy policy) {
        char[] password = new char[policy.length()];
        StringBuilder allCharacters = new StringBuilder();
        int position = 0;
        for (CharacterSet set : policy.characterSets()) {
            password[position] = randomCharacterFrom(set.characters());
            position++;
            allCharacters.append(set.characters());
        }
        while (position < password.length) {
            password[position] = randomCharacterFrom(allCharacters.toString());
            position++;
        }
        shuffle(password);
        return password;
    }

    private char randomCharacterFrom(String characters) {
        return characters.charAt(random.nextInt(characters.length()));
    }

    /**
     * Without the shuffle, the password would always start with one lowercase letter, then
     * one uppercase letter, and so on, which makes it easier to guess.
     *
     * <p>This is the Fisher-Yates shuffle: going from the end to the start, each position
     * swaps with a random position at or before it. Every order is then equally likely.
     */
    private void shuffle(char[] password) {
        for (int i = password.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char swapped = password[i];
            password[i] = password[j];
            password[j] = swapped;
        }
    }
}
