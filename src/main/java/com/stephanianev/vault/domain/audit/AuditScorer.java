package com.stephanianev.vault.domain.audit;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;

/**
 * Turns findings into scores from 0 to 100, for one entry and for the whole vault.
 *
 * <p>Each entry starts at 100 and loses the penalty of each of its findings, but never goes
 * below 0. The vault score is the average over all entries, rounded to a whole number. Each
 * check decides the penalties of its own findings.
 */
public class AuditScorer {

    public static final int MAX_SCORE = 100;
    private static final int MIN_SCORE = 0;

    /**
     * Scores one entry.
     *
     * @param findingsOfEntry the findings of this entry only; may be empty
     * @return the entry score; 100 when there are no findings
     */
    public int scoreEntry(List<Finding> findingsOfEntry) {
        int score = MAX_SCORE;
        for (Finding finding : findingsOfEntry) {
            score -= finding.penalty();
        }
        return Math.max(MIN_SCORE, score);
    }

    /**
     * Scores the vault.
     *
     * @param entryScores the score of every entry, those without findings included
     * @return the vault score; 100 when there are no entries, so it never divides by zero
     */
    public int scoreVault(List<Integer> entryScores) {
        if (entryScores.isEmpty()) {
            return MAX_SCORE;
        }
        int total = 0;
        for (int entryScore : entryScores) {
            total += entryScore;
        }
        // Math.round rounds .5 up, so an average of 82.5 gives 83.
        return (int) Math.round((double) total / entryScores.size());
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
}
