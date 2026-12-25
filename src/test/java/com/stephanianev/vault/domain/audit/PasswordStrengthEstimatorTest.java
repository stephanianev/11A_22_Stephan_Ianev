package com.stephanianev.vault.domain.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks that predictable passwords rate far below random ones (audit rating CF1) and that
 * any password can be rated (CF4), with a small fixed word list.
 *
 * <p>The expected scores are worked out by hand: bits / 70 x 100, rounded.
 */
class PasswordStrengthEstimatorTest {

    private final PasswordStrengthEstimator estimator =
            new PasswordStrengthEstimator(Set.of("password", "Dragon", "summer", "pass"));

    // CF1: one password for each kind of piece.
    @ParameterizedTest
    @CsvSource({
            "dragon,   14, COMMON_WORD",        // 10 bits
            "DRAGON,   16, COMMON_WORD",        // 10 + 1 for the capitals
            "p@$$w0rd, 16, COMMON_WORD",        // 10 + 1 for the swapped characters
            "zzzz,     10, REPEATED_CHARACTER", // log2(26) + log2(4) = 6.7 bits
            "efgh,     10, SEQUENCE",           // 6.7 bits
            "4321,      8, SEQUENCE",           // log2(10) + log2(4) = 5.3 bits
            "qwer,     10, KEYBOARD_ROW",       // 6.7 bits
            "lkjh,     10, KEYBOARD_ROW",       // 6.7 bits, a row backwards
            "1987,     10, YEAR"                // 7 bits
    })
    void eachKindOfPieceIsFound(String password, int score, PredictablePiece piece) {
        PasswordStrength strength = estimator.estimate(password);

        assertEquals(new PasswordStrength(score, Set.of(piece)), strength);
    }

    // CF1: the pieces of one password are added up: 11 + 7 = 18 bits.
    @Test
    void piecesAreAddedUp() {
        PasswordStrength strength = estimator.estimate("P@ssw0rd2024");

        assertEquals(new PasswordStrength(26,
                Set.of(PredictablePiece.COMMON_WORD, PredictablePiece.YEAR)), strength);
    }

    // CF1: these pass every rule of PasswordStrengthRules, which is why the estimator exists.
    @ParameterizedTest
    @ValueSource(strings = {
            "P@ssw0rd2024", "Summer2024!!", "passwordpassword1", "abcdefghijklmnop"
    })
    void predictablePasswordsGetLessThanHalf(String password) {
        assertTrue(estimator.estimate(password).score() < 50);
    }

    // CF1: the first part counts in full and every repetition together only 1 bit. "Kolibri7"
    // has 8 x log2(62) = 47.6 bits, "Kol7" 23.8 and "xy9" 3 x log2(36) = 15.5.
    @ParameterizedTest
    @CsvSource({
            "Kolibri7Kolibri7, 69",
            "Kolibri7kOL1BRI7, 69",         // other capitals, and 1 for i
            "Kolibri7Kolibri7Kolibri7, 69", // typed three times
            "Kol7Kol7,         35",         // the shortest part that counts
            "xy9xy9xy9xy9xy9,  24"          // a shorter part, but repeated often
    })
    void repeatingAPasswordAddsAlmostNothing(String password, int score) {
        assertEquals(new PasswordStrength(score, Set.of(PredictablePiece.REPEATED_PART)),
                estimator.estimate(password));
    }

    // CF1: three characters can repeat by chance in a random password.
    @Test
    void threeRepeatedCharactersAreIgnored() {
        assertEquals(Set.of(), estimator.estimate("kX9#mQkX9$vLp").pieces());
    }

    // CF1: random characters of the shortest length the generator allows.
    @ParameterizedTest
    @ValueSource(strings = {"Tq7#vLm2@xRw", "Tq7KvLm2RxWb", "mvtkqhzrwbnxjdpl"})
    void randomPasswordsGetFullStrength(String password) {
        assertEquals(new PasswordStrength(100, Set.of()), estimator.estimate(password));
    }

    // CF1: pieces shorter than the minimum, and symbols that are neighbours only in the
    // computer's own order, say nothing about a password.
    @Test
    void shortOrAccidentalPiecesAreIgnored() {
        assertEquals(Set.of(), estimator.estimate("ab7qwe()*zz").pieces());
    }

    // CF4
    @Test
    void emptyPasswordScoresZero() {
        assertEquals(new PasswordStrength(0, Set.of()), estimator.estimate(""));
    }

    // CF4: the longest password an entry can hold.
    @Test
    void longestPasswordNeverScoresOver100() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < 500; i++) {
            // Every second character from the Chinese ones on, so nothing repeats and no two
            // neighbours are a sequence.
            password.append((char) ('\u4E00' + 2 * i));
        }

        assertEquals(100, estimator.estimate(password.toString()).score());
    }

    // CF4: Cyrillic letters count as letters.
    @Test
    void cyrillicPasswordIsRated() {
        assertEquals(100, estimator.estimate("жщюкпвмзгрлтхбцф").score());
    }

    // CF4: "İ" becomes two characters in a normal lowercase conversion, which would move
    // every later position by one and miss the word.
    @Test
    void wordAfterATurkishLetterIsStillFound() {
        assertEquals(Set.of(PredictablePiece.COMMON_WORD),
                estimator.estimate("İdragon").pieces());
    }
}
