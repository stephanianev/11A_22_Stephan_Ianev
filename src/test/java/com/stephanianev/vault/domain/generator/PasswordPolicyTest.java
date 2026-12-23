package com.stephanianev.vault.domain.generator;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;

/**
 * Checks that {@code build()} rejects every policy that would give weak or impossible
 * passwords, and accepts the policies at the limits (CF2).
 */
class PasswordPolicyTest {

    private final PasswordStrengthRules rules = new PasswordStrengthRules(Set.of());

    // CF2
    @Test
    void noCharacterSetIsRejected() {
        PasswordPolicy.Builder builder = PasswordPolicy.builder(rules).length(20);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                builder::build);

        assertTrue(error.getMessage().contains("at least one kind of character"));
    }

    // CF2: one character below the minimum, even with all four sets.
    @Test
    void elevenCharactersAreRejected() {
        PasswordPolicy.Builder builder = PasswordPolicy.builder(rules)
                .length(11).lowercase().uppercase().digits().symbols();

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                builder::build);

        assertTrue(error.getMessage().contains("shorter than 12 characters"));
    }

    // CF2: digits alone are weak at any length.
    @Test
    void digitsOnlyAreRejected() {
        PasswordPolicy.Builder builder = PasswordPolicy.builder(rules).length(30).digits();

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                builder::build);

        assertTrue(error.getMessage().contains("only digits"));
    }

    // CF2: 15 characters is the longest medium length, which needs 3 sets.
    @Test
    void fifteenCharactersFromTwoSetsAreRejected() {
        PasswordPolicy.Builder builder =
                PasswordPolicy.builder(rules).length(15).lowercase().digits();

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                builder::build);

        assertTrue(error.getMessage().contains("kinds of characters"));
    }

    // CF2: one character more than an entry can hold.
    @Test
    void moreCharactersThanAnEntryHoldsAreRejected() {
        PasswordPolicy.Builder builder = PasswordPolicy.builder(rules)
                .length(PasswordPolicy.MAX_LENGTH + 1).lowercase().uppercase();

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                builder::build);

        assertTrue(error.getMessage().contains("at most 500 characters"));
    }

    // CF2: the shortest length with the fewest sets allowed for it.
    @Test
    void twelveCharactersFromThreeSetsAreAccepted() {
        PasswordPolicy.Builder builder =
                PasswordPolicy.builder(rules).length(12).lowercase().uppercase().digits();

        assertDoesNotThrow(builder::build);
    }

    // CF2: the deliberate exception. Like a long passphrase, 16 or more characters need only
    // one set, so this is not a mistake to "fix".
    @Test
    void sixteenCharactersFromOneSetAreAccepted() {
        PasswordPolicy.Builder builder = PasswordPolicy.builder(rules).length(16).lowercase();

        assertDoesNotThrow(builder::build);
    }

    // CF2: the longest length an entry can hold.
    @Test
    void maximumLengthIsAccepted() {
        PasswordPolicy.Builder builder =
                PasswordPolicy.builder(rules).length(PasswordPolicy.MAX_LENGTH).symbols();

        assertDoesNotThrow(builder::build);
    }

    // CF2: the design plan's default is 20 characters.
    @Test
    void lengthDefaultsToTwenty() {
        PasswordPolicy policy = PasswordPolicy.builder(rules)
                .lowercase().uppercase().digits().symbols().build();

        assertEquals(20, policy.length());
    }
}
