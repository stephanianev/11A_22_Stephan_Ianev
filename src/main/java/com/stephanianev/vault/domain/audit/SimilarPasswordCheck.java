package com.stephanianev.vault.domain.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Flags passwords that are only a small change of another entry's password, for example
 * "Falcon#2023" and "falcon#2024!". Someone who learns one of them tries such changes first.
 *
 * <p>Two passwords are similar if their cores are the same: the password in lowercase, without
 * everything after its last letter. Identical passwords are left to
 * {@link ReusedPasswordCheck}.
 */
public class SimilarPasswordCheck implements PasswordCheck {

    public static final String CHECK_TYPE = "SIMILAR_PASSWORD";

    private static final int PENALTY = 20;

    /** Shorter cores, such as "ab" in "ab#7391", can be the same by chance. */
    private static final int MIN_CORE_LENGTH = 4;

    @Override
    public List<Finding> run(AuditContext context) {
        List<Finding> findings = new ArrayList<>();
        for (VaultEntry entry : context.entries()) {
            List<String> similarTitles = titlesWithSimilarPassword(entry, context.entries());
            if (!similarTitles.isEmpty()) {
                String message = "Similar password: almost the same as for "
                        + String.join(", ", similarTitles) + ".";
                findings.add(new Finding(entry.id(), CHECK_TYPE, Severity.MEDIUM, PENALTY,
                        message));
            }
        }
        return findings;
    }

    private List<String> titlesWithSimilarPassword(VaultEntry entry, List<VaultEntry> entries) {
        List<String> titles = new ArrayList<>();
        for (VaultEntry other : entries) {
            if (areSimilar(entry.details().password(), other.details().password())) {
                titles.add(other.details().title());
            }
        }
        return titles;
    }

    /** An entry is never similar to itself, because its password is identical. */
    private boolean areSimilar(String password, String otherPassword) {
        if (password.equals(otherPassword)) {
            return false;
        }
        String core = coreOf(password);
        return core.length() >= MIN_CORE_LENGTH && core.equals(coreOf(otherPassword));
    }

    /** For example "falcon" for "Falcon#2024!", and an empty text for "123456". */
    private String coreOf(String password) {
        int end = password.length();
        while (end > 0 && !Character.isLetter(password.charAt(end - 1))) {
            end--;
        }
        return password.substring(0, end).toLowerCase(Locale.ROOT);
    }
}
