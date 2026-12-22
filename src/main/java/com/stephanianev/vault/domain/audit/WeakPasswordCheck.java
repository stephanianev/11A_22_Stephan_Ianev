package com.stephanianev.vault.domain.audit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Flags passwords that {@link PasswordStrengthRules} calls weak, and names every rule each one
 * breaks.
 */
public class WeakPasswordCheck implements PasswordCheck {

    public static final String CHECK_TYPE = "WEAK_PASSWORD";

    private final PasswordStrengthRules rules;

    public WeakPasswordCheck(PasswordStrengthRules rules) {
        this.rules = rules;
    }

    @Override
    public List<Finding> run(AuditContext context) {
        List<Finding> findings = new ArrayList<>();
        for (VaultEntry entry : context.entries()) {
            List<Weakness> weaknesses = findWeaknesses(entry.details().password());
            if (!weaknesses.isEmpty()) {
                findings.add(new Finding(entry.id(), CHECK_TYPE, Severity.HIGH,
                        "Weak password: " + describe(weaknesses) + "."));
            }
        }
        return findings;
    }

    /** Wipes the char[] copy afterwards; the String in the entry cannot be wiped. */
    private List<Weakness> findWeaknesses(String password) {
        char[] characters = password.toCharArray();
        try {
            return rules.findWeaknesses(characters);
        } finally {
            Arrays.fill(characters, '\0');
        }
    }

    /** For example "shorter than 12 characters, only digits". */
    private String describe(List<Weakness> weaknesses) {
        List<String> descriptions = new ArrayList<>();
        for (Weakness weakness : weaknesses) {
            descriptions.add(weakness.description());
        }
        return String.join(", ", descriptions);
    }
}
