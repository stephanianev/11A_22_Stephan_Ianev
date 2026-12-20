package com.stephanianev.vault.domain.audit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks the strength rules at their limits (CF1), with a small fixed list of common
 * passwords instead of the bundled one.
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
}
