package com.stephanianev.vault.domain.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Flags passwords that contain the entry's own username or title, ignoring letter case, for
 * example the username "steph" in the password "Steph2024!".
 */
public class UsernameInPasswordCheck implements PasswordCheck {

    public static final String CHECK_TYPE = "USERNAME_IN_PASSWORD";

    private static final int PENALTY = 15;

    /**
     * Shorter values are ignored. A one- or two-letter username such as "jo" appears in many
     * unrelated passwords by chance, and an empty username would be "contained" in every
     * password.
     */
    private static final int MIN_LENGTH_TO_CHECK = 3;

    @Override
    public List<Finding> run(AuditContext context) {
        List<Finding> findings = new ArrayList<>();
        for (VaultEntry entry : context.entries()) {
            EntryDetails details = entry.details();
            boolean hasUsername = contains(details.password(), details.username());
            boolean hasTitle = contains(details.password(), details.title());
            if (hasUsername || hasTitle) {
                findings.add(new Finding(entry.id(), CHECK_TYPE, Severity.MEDIUM, PENALTY,
                        message(hasUsername, hasTitle)));
            }
        }
        return findings;
    }

    private boolean contains(String password, String value) {
        if (value.length() < MIN_LENGTH_TO_CHECK) {
            return false;
        }
        String lowercasePassword = password.toLowerCase(Locale.ROOT);
        return lowercasePassword.contains(value.toLowerCase(Locale.ROOT));
    }

    private String message(boolean hasUsername, boolean hasTitle) {
        if (hasUsername && hasTitle) {
            return "The password contains its username and its title.";
        }
        if (hasUsername) {
            return "The password contains its username.";
        }
        return "The password contains its title.";
    }
}
