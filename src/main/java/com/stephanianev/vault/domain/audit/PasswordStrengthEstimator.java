package com.stephanianev.vault.domain.audit;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Estimates how many guesses a password would take.
 *
 * <p>Guesses are counted in bits: each extra bit doubles the number of guesses, so 10 bits are
 * about 1,000 guesses. The estimator reads the password from left to right. At each position it
 * takes the longest predictable piece that starts there, or else a single character, and adds
 * up the bits of all pieces. For example, "Dragon2024x" is a common word (11 bits), a year
 * (7 bits) and one character (6 bits). That is 24 bits, while 11 random characters of the same
 * kinds have 65.
 *
 * <p>It is an estimate. A word that is not on the list counts as random letters, so a
 * passphrase of such words is rated higher than it deserves.
 */
public class PasswordStrengthEstimator {

    /**
     * From this many bits on, a password scores 100. The weakest password the generator may
     * make, 12 random characters of three kinds, has about 71.
     */
    private static final double FULL_STRENGTH_BITS = 70;
    private static final int MAX_SCORE = 100;

    /** The list has about 1,000 words, and 2 to the power of 10 is 1,024. */
    private static final double WORD_BITS = 10;

    /** Trying capitals or swapped characters as well costs an attacker a little more. */
    private static final double CHANGED_WORD_EXTRA_BITS = 1;

    /** Not 200 years = 7.6 bits, because people mostly pick recent years. */
    private static final double YEAR_BITS = 7;
    private static final int YEAR_LENGTH = 4;

    /** Typing something again is one of the first changes an attacker tries. */
    private static final double REPEATED_PART_BITS = 1;

    /** Shorter pieces appear in random passwords by chance. */
    private static final int MIN_WORD_LENGTH = 4;
    private static final int MIN_RUN_LENGTH = 3;
    private static final int MIN_KEYBOARD_LENGTH = 4;
    private static final int MIN_REPEATED_PART_LENGTH = 4;

    /** The rows of a keyboard, forwards and backwards. */
    private static final List<String> KEYBOARD_ROWS = List.of(
            "1234567890", "0987654321",
            "qwertyuiop", "poiuytrewq",
            "asdfghjkl", "lkjhgfdsa",
            "zxcvbnm", "mnbvcxz");

    // How many characters of each kind there are to choose from.
    private static final int LETTERS = 26;
    private static final int DIGITS = 10;
    private static final int SYMBOLS = 33;

    /** In lowercase. */
    private final Set<String> commonWords;

    /**
     * One step of reading the password.
     *
     * @param kind   what was found, or null for a single ordinary character
     * @param length how many characters it covers
     * @param bits   how hard it is to guess
     */
    private record Piece(PredictablePiece kind, int length, double bits) {
    }

    /**
     * @param commonWords the words and well-known passwords an attacker tries first, in any
     *                    letter case; those shorter than 4 characters are ignored
     */
    public PasswordStrengthEstimator(Set<String> commonWords) {
        this.commonWords = new HashSet<>();
        for (String word : commonWords) {
            if (word.length() >= MIN_WORD_LENGTH) {
                this.commonWords.add(word.toLowerCase(Locale.ROOT));
            }
        }
    }

    /**
     * Rates one password.
     *
     * @param password the password; an empty one scores 0
     * @return the score and the kinds of predictable pieces, never the pieces themselves
     */
    public PasswordStrength estimate(String password) {
        String lowercase = toLowercase(password);
        String unswapped = undoSwaps(lowercase);
        double bitsPerCharacter = bitsPerCharacter(password);

        Set<PredictablePiece> kinds = EnumSet.noneOf(PredictablePiece.class);
        double totalBits = 0;
        int position = 0;
        while (position < password.length()) {
            Piece piece = new Piece(null, 1, bitsPerCharacter);
            piece = better(piece, findWord(password, lowercase, unswapped, position));
            piece = better(piece, findRun(lowercase, position, bitsPerCharacter));
            piece = better(piece, findKeyboardRow(lowercase, position, bitsPerCharacter));
            piece = better(piece, findYear(password, position));
            piece = better(piece, findRepeatedPart(unswapped, position));

            if (piece.kind() != null) {
                kinds.add(piece.kind());
            }
            totalBits += piece.bits();
            position += piece.length();
        }

        long score = Math.round(totalBits / FULL_STRENGTH_BITS * MAX_SCORE);
        return new PasswordStrength((int) Math.min(MAX_SCORE, score), kinds);
    }

    /**
     * Picks the longer piece, or the one that is easier to guess if both are equally long.
     *
     * @param found may be null, which means that nothing was found
     */
    private Piece better(Piece current, Piece found) {
        if (found == null || found.length() < current.length()) {
            return current;
        }
        if (found.length() == current.length() && found.bits() >= current.bits()) {
            return current;
        }
        return found;
    }

    /** Finds the longest common word that starts here, also written like "P@ssw0rd". */
    private Piece findWord(String password, String lowercase, String unswapped, int start) {
        String longestWord = "";
        for (String word : commonWords) {
            boolean matches = lowercase.startsWith(word, start)
                    || unswapped.startsWith(word, start);
            if (matches && word.length() > longestWord.length()) {
                longestWord = word;
            }
        }
        if (longestWord.isEmpty()) {
            return null;
        }
        boolean isUnchanged = password.startsWith(longestWord, start);
        double bits = isUnchanged ? WORD_BITS : WORD_BITS + CHANGED_WORD_EXTRA_BITS;
        return new Piece(PredictablePiece.COMMON_WORD, longestWord.length(), bits);
    }

    /** Finds "aaaa" (step 0), "abcd" (step 1) or "4321" (step -1). */
    private Piece findRun(String lowercase, int start, double bitsPerCharacter) {
        if (start + 1 >= lowercase.length()) {
            return null;
        }
        int step = lowercase.charAt(start + 1) - lowercase.charAt(start);
        if (step < -1 || step > 1) {
            return null;
        }
        int end = start + 1;
        while (end < lowercase.length() && continuesRun(lowercase, end, step)) {
            end++;
        }
        int length = end - start;
        if (length < MIN_RUN_LENGTH) {
            return null;
        }
        PredictablePiece kind = step == 0
                ? PredictablePiece.REPEATED_CHARACTER : PredictablePiece.SEQUENCE;
        return new Piece(kind, length, patternBits(length, bitsPerCharacter));
    }

    private boolean continuesRun(String lowercase, int index, int step) {
        char previous = lowercase.charAt(index - 1);
        char current = lowercase.charAt(index);
        if (current - previous != step) {
            return false;
        }
        if (step == 0) {
            return true;
        }
        // Symbols have an order in the computer, such as ( ) *, but nobody types it as one.
        return Character.isLetterOrDigit(previous) && Character.isLetterOrDigit(current);
    }

    private Piece findKeyboardRow(String lowercase, int start, double bitsPerCharacter) {
        int longest = 0;
        for (String row : KEYBOARD_ROWS) {
            int end = start + 1;
            while (end <= lowercase.length() && row.contains(lowercase.substring(start, end))) {
                end++;
            }
            // The loop stops one character after the last match.
            longest = Math.max(longest, end - 1 - start);
        }
        if (longest < MIN_KEYBOARD_LENGTH) {
            return null;
        }
        return new Piece(PredictablePiece.KEYBOARD_ROW, longest,
                patternBits(longest, bitsPerCharacter));
    }

    /** Finds a year from 1900 to 2099. */
    private Piece findYear(String password, int start) {
        if (start + YEAR_LENGTH > password.length()) {
            return null;
        }
        String candidate = password.substring(start, start + YEAR_LENGTH);
        if (!candidate.matches("(19|20)[0-9][0-9]")) {
            return null;
        }
        return new Piece(PredictablePiece.YEAR, YEAR_LENGTH, YEAR_BITS);
    }

    /**
     * Finds the longest part starting here that already appeared earlier, such as the second
     * half of "Kolibri7kolibri7". Capitals and swapped characters make no difference.
     *
     * <p>The two parts may overlap. In "xy9xy9xy9", the part from the second "x" on repeats
     * the part from the first "x" on, so everything after the first "xy9" is one piece.
     */
    private Piece findRepeatedPart(String unswapped, int start) {
        int longest = 0;
        for (int earlierStart = 0; earlierStart < start; earlierStart++) {
            longest = Math.max(longest, countEqualCharacters(unswapped, earlierStart, start));
        }
        if (longest < MIN_REPEATED_PART_LENGTH) {
            return null;
        }
        return new Piece(PredictablePiece.REPEATED_PART, longest, REPEATED_PART_BITS);
    }

    /** Counts how many characters are the same when reading on from both positions. */
    private int countEqualCharacters(String text, int earlierStart, int start) {
        int count = 0;
        while (start + count < text.length()
                && text.charAt(earlierStart + count) == text.charAt(start + count)) {
            count++;
        }
        return count;
    }

    /** An attacker only has to guess where the pattern starts and how long it is. */
    private double patternBits(int length, double bitsPerCharacter) {
        return bitsPerCharacter + log2(length);
    }

    /** For example, only lowercase letters give log2(26) = 4.7 bits for each character. */
    private double bitsPerCharacter(String password) {
        boolean hasLowercase = false;
        boolean hasUppercase = false;
        boolean hasDigit = false;
        boolean hasSymbol = false;
        for (char character : password.toCharArray()) {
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

        int choices = 0;
        choices += hasLowercase ? LETTERS : 0;
        choices += hasUppercase ? LETTERS : 0;
        choices += hasDigit ? DIGITS : 0;
        choices += hasSymbol ? SYMBOLS : 0;
        return log2(choices);
    }

    private double log2(double value) {
        return Math.log(value) / Math.log(2);
    }

    /**
     * Converts character by character, so every position stays the same as in the password.
     * {@code String.toLowerCase} can make a text longer: it turns the Turkish letter "İ" into
     * two characters.
     */
    private String toLowercase(String password) {
        StringBuilder result = new StringBuilder();
        for (char character : password.toCharArray()) {
            result.append(Character.toLowerCase(character));
        }
        return result.toString();
    }

    /** Turns "p@ssw0rd" back into "password". */
    private String undoSwaps(String lowercase) {
        return lowercase.replace('@', 'a')
                .replace('0', 'o')
                .replace('1', 'i')
                .replace('3', 'e')
                .replace('$', 's')
                .replace('5', 's');
    }
}
