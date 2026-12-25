package com.stephanianev.vault.domain.audit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Flags passwords that break a rule of {@link PasswordStrengthRules} or that
 * {@link PasswordStrengthEstimator} finds easier to guess than a random password. The finding
 * names every broken rule and every kind of predictable piece.
 *
 * <p>The easier a password is to guess, the more points it costs. A broken rule always costs at
 * least {@link #MIN_BROKEN_RULE_PENALTY}, also when the password is random, for example with 11
 * characters.
 */
public class WeakPasswordCheck implements PasswordCheck {

    public static final String CHECK_TYPE = "WEAK_PASSWORD";

    private static final int MIN_BROKEN_RULE_PENALTY = 35;

    /** Below this strength a password is a High finding even if it breaks no rule. */
    private static final int MIN_MEDIUM_STRENGTH = 70;

    private final PasswordStrengthRules rules;
    private final PasswordStrengthEstimator estimator;

    /**
     * @param rules     the rules every password has to follow
     * @param estimator rates how hard a password is to guess
     */
    public WeakPasswordCheck(PasswordStrengthRules rules, PasswordStrengthEstimator estimator) {
        this.rules = rules;
        this.estimator = estimator;
    }

    @Override
    public List<Finding> run(AuditContext context) {
        List<Finding> findings = new ArrayList<>();
        for (VaultEntry entry : context.entries()) {
            String password = entry.details().password();
            List<Weakness> weaknesses = findWeaknesses(password);
            PasswordStrength strength = estimator.estimate(password);
            int penalty = penalty(weaknesses, strength);
            if (penalty > 0) {
                findings.add(new Finding(entry.id(), CHECK_TYPE,
                        severity(weaknesses, strength), penalty,
                        "Weak password: " + describe(weaknesses, strength) + "."));
            }
        }
        return findings;
    }

    private int penalty(List<Weakness> weaknesses, PasswordStrength strength) {
        int penalty = AuditScorer.MAX_SCORE - strength.score();
        if (weaknesses.isEmpty()) {
            return penalty;
        }
        return Math.max(MIN_BROKEN_RULE_PENALTY, penalty);
    }

    private Severity severity(List<Weakness> weaknesses, PasswordStrength strength) {
        boolean isHigh = !weaknesses.isEmpty() || strength.score() < MIN_MEDIUM_STRENGTH;
        return isHigh ? Severity.HIGH : Severity.MEDIUM;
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

    /**
     * For example "shorter than 12 characters, contains a year". There is always a reason: a
     * password that follows every rule and has no predictable piece has full strength.
     */
    private String describe(List<Weakness> weaknesses, PasswordStrength strength) {
        List<String> descriptions = new ArrayList<>();
        for (Weakness weakness : weaknesses) {
            descriptions.add(weakness.description());
        }
        for (PredictablePiece piece : strength.pieces()) {
            descriptions.add(piece.description());
        }
        return String.join(", ", descriptions);
    }
}
