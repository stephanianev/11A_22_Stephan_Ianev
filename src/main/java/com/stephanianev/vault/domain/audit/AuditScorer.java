package com.stephanianev.vault.domain.audit;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;

/**
 * Turns findings into a score from 0 to 100.
 *
 * <p>Each entry starts at 100 and loses points for its findings, but never goes below 0. The
 * vault score is the average over all entries, rounded to a whole number. With the four
 * checks an entry can lose at most 35 + 35 + 15 + 15 = 100 points, so scores really span
 * 0 to 100.
 */
public class AuditScorer {

    public static final int MAX_SCORE = 100;
    private static final int MIN_SCORE = 0;

    private static final int HIGH_PENALTY = 35;
    private static final int MEDIUM_PENALTY = 15;

    /**
     * Scores the vault.
     *
     * @param findings   the findings of all checks
     * @param entryCount how many entries were audited, those without findings included
     * @return the vault score; 100 when there are no entries, so it never divides by zero
     */
    public int score(List<Finding> findings, int entryCount) {
        if (entryCount == 0) {
            return MAX_SCORE;
        }
        Map<UUID, Integer> penaltyPerEntry = new HashMap<>();
        for (Finding finding : findings) {
            // merge adds the penalty to the entry's total, or starts the total if it has none.
            penaltyPerEntry.merge(finding.entryId(), penaltyOf(finding.severity()), Integer::sum);
        }

        int total = 0;
        for (int penalty : penaltyPerEntry.values()) {
            total += Math.max(MIN_SCORE, MAX_SCORE - penalty);
        }
        int entriesWithoutFindings = entryCount - penaltyPerEntry.size();
        total += entriesWithoutFindings * MAX_SCORE;

        // Math.round rounds .5 up, so an average of 82.5 gives 83.
        return (int) Math.round((double) total / entryCount);
    }

    /**
     * Counts entries, not findings: an entry with two High findings counts once.
     *
     * @param findings the findings of all checks
     * @return how many entries have at least one High finding
     */
    public int countEntriesWithHighFinding(List<Finding> findings) {
        Set<UUID> entries = new HashSet<>();
        for (Finding finding : findings) {
            if (finding.severity() == Severity.HIGH) {
                entries.add(finding.entryId());
            }
        }
        return entries.size();
    }

    private int penaltyOf(Severity severity) {
        return switch (severity) {
            case HIGH -> HIGH_PENALTY;
            case MEDIUM -> MEDIUM_PENALTY;
        };
    }
}
