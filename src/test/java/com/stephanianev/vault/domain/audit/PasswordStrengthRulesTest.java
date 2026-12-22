package com.stephanianev.vault.domain.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks the strength rules at their limits (CF1), with a small fixed list of common
 * passwords instead of the bundled one. The tests of findWeaknesses check that the audit can
 * say exactly why a password is weak (health audit CF1).
 */
class PasswordStrengthRulesTest {

    private final PasswordStrengthRules rules =
            new PasswordStrengthRules(Set.of("correcthorsebattery", "Sunshine2024"));

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Abcdefgh1!x",         // 11 characters, all four classes
            "abcdefghijk1",        // 12 characters, 2 classes
            "abcdefghijklmn1",     // 15 characters, 2 classes
            "1111111111111111",     // one character repeated
            "adminadminadminadmin", // 5 different characters
            "AaBbCcDdEeAaBbCcDdEe", // 5 different characters, ignoring case
            "12345678901234567",    // only digits
            "correcthorsebattery", // long enough, but on the list
            "CorrectHorseBattery", // on the list in another letter case
            "sUNSHINE2024"         // the list entry itself has an uppercase letter
    })
    void weakPasswords(String password) {
        assertTrue(rules.isWeak(password.toCharArray()));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Abcdefghijk1",         // 12 characters: lowercase, uppercase, digit
            "abcdefghij1!",         // 12 characters: lowercase, digit, symbol
            "ABCDEFGHIJ 1",         // 12 characters: uppercase, digit, space as a symbol
            "abcdefghijklmnop",     // 16 characters, 1 class
            "abcdefabcdefabcdef",   // exactly 6 different characters
            "1234567890123456x",    // not only digits
            "correcthorsebattery1"  // only contains a common password
    })
    void passwordsThatAreNotWeak(String password) {
        assertFalse(rules.isWeak(password.toCharArray()));
    }

    // Health audit CF1: every broken rule is named.
    @Test
    void shortDigitsPasswordNamesEveryRuleItBreaks() {
        List<Weakness> weaknesses = rules.findWeaknesses("12345".toCharArray());

        assertEquals(List.of(Weakness.TOO_SHORT, Weakness.TOO_FEW_DIFFERENT_CHARACTERS,
                Weakness.ONLY_DIGITS), weaknesses);
    }

    // Health audit CF1: 12 to 15 characters with two kinds of characters.
    @Test
    void mediumLengthPasswordIsNamedForTooFewKinds() {
        List<Weakness> weaknesses = rules.findWeaknesses("abcdefghijk1".toCharArray());

        assertEquals(List.of(Weakness.TOO_FEW_KINDS_OF_CHARACTERS), weaknesses);
    }

    // Health audit CF1: 11 characters of two kinds is named only for being short.
    @Test
    void shortPasswordIsNamedOnlyForBeingShort() {
        List<Weakness> weaknesses = rules.findWeaknesses("abcdefghij1".toCharArray());

        assertEquals(List.of(Weakness.TOO_SHORT), weaknesses);
    }

    // Health audit CF1: an empty password is not "only digits".
    @Test
    void emptyPasswordIsNotNamedAsOnlyDigits() {
        List<Weakness> weaknesses = rules.findWeaknesses(new char[0]);

        assertEquals(List.of(Weakness.TOO_SHORT, Weakness.TOO_FEW_DIFFERENT_CHARACTERS),
                weaknesses);
    }

    // Health audit CF1
    @Test
    void commonPasswordIsNamedAsCommon() {
        List<Weakness> weaknesses = rules.findWeaknesses("CorrectHorseBattery".toCharArray());

        assertEquals(List.of(Weakness.COMMON), weaknesses);
    }
}
