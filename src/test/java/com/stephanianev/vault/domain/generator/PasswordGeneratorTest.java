package com.stephanianev.vault.domain.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;

/**
 * Checks that generated passwords are never weak (CF1), and that they contain every chosen
 * character set and nothing else (CF3).
 *
 * <p>The passwords are random, so each test draws many of them. A rare mistake, such as a
 * missing set in one draw out of a few hundred, would still be caught almost every time.
 */
class PasswordGeneratorTest {

    private static final int DRAWS = 1_000;

    private final PasswordStrengthRules rules =
            new PasswordStrengthRules(Set.of("correcthorsebattery"));
    private final PasswordGenerator generator = new PasswordGenerator(rules);

    // CF1: the design plan's default, 20 characters from all four sets.
    @Test
    void defaultPolicyNeverGivesAWeakPassword() {
        PasswordPolicy policy = PasswordPolicy.builder(rules)
                .lowercase().uppercase().digits().symbols().build();

        assertNoWeakPasswords(policy);
    }

    // CF1: the tightest medium-length policy, 12 characters from 3 sets.
    @Test
    void shortestAllowedPolicyNeverGivesAWeakPassword() {
        PasswordPolicy policy =
                PasswordPolicy.builder(rules).length(12).lowercase().uppercase().digits().build();

        assertNoWeakPasswords(policy);
    }

    // CF1: the tightest long policy, 16 characters from one set.
    @Test
    void longOneSetPolicyNeverGivesAWeakPassword() {
        PasswordPolicy policy = PasswordPolicy.builder(rules).length(16).lowercase().build();

        assertNoWeakPasswords(policy);
    }

    // CF3: 12 characters leave little room, so a missing set would show up quickly.
    @Test
    void everyChosenSetAppearsInEveryPassword() {
        PasswordPolicy policy = PasswordPolicy.builder(rules)
                .length(12).lowercase().uppercase().digits().symbols().build();

        for (int i = 0; i < DRAWS; i++) {
            String password = generator.generate(policy);
            for (CharacterSet set : CharacterSet.values()) {
                assertTrue(containsAnyOf(password, set.characters()),
                        "a password is missing a character from " + set);
            }
        }
    }

    // CF3
    @Test
    void setsThatWereNotChosenNeverAppear() {
        PasswordPolicy policy =
                PasswordPolicy.builder(rules).length(16).lowercase().digits().build();
        String allowed = CharacterSet.LOWERCASE.characters() + CharacterSet.DIGITS.characters();

        for (int i = 0; i < DRAWS; i++) {
            String password = generator.generate(policy);
            for (char character : password.toCharArray()) {
                assertTrue(allowed.indexOf(character) >= 0,
                        "a password contains a character from a set that was not chosen");
            }
        }
    }

    private void assertNoWeakPasswords(PasswordPolicy policy) {
        for (int i = 0; i < DRAWS; i++) {
            String password = generator.generate(policy);
            assertEquals(policy.length(), password.length());
            assertFalse(rules.isWeak(password.toCharArray()), "a generated password is weak");
        }
    }

    private static boolean containsAnyOf(String password, String characters) {
        for (char character : password.toCharArray()) {
            if (characters.indexOf(character) >= 0) {
                return true;
            }
        }
        return false;
    }
}
