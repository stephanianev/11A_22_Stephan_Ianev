package com.stephanianev.vault.domain.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;

/** Checks the score rules of design plan 3.2 at their limits (CF2). */
class AuditScorerTest {

    private static final UUID ENTRY = UUID.randomUUID();

    private final AuditScorer scorer = new AuditScorer();

    // CF2
    @Test
    void entryWithoutFindingsScores100() {
        assertEquals(100, scorer.scoreEntry(List.of()));
    }

    // CF2: 100 - 30 - 15 = 55.
    @Test
    void penaltiesOfAnEntryAreAddedUp() {
        List<Finding> findings = List.of(finding(ENTRY, Severity.HIGH, 30),
                finding(ENTRY, Severity.MEDIUM, 15));

        assertEquals(55, scorer.scoreEntry(findings));
    }

    // CF2: 100 - 92 - 50 would be -42 without the floor.
    @Test
    void entryNeverGoesBelowZero() {
        List<Finding> findings = List.of(finding(ENTRY, Severity.HIGH, 92),
                finding(ENTRY, Severity.HIGH, 50));

        assertEquals(0, scorer.scoreEntry(findings));
    }

    // CF2: the safety net against dividing by zero.
    @Test
    void emptyVaultScores100() {
        assertEquals(100, scorer.scoreVault(List.of()));
    }

    // CF2: (100 + 65) / 2 = 82.5, which rounds up to 83.
    @Test
    void averageIsRoundedHalfUp() {
        assertEquals(83, scorer.scoreVault(List.of(100, 65)));
    }

    // CF2: the High count counts entries, not findings.
    @Test
    void highCountCountsEntriesNotFindings() {
        UUID twiceHigh = UUID.randomUUID();
        UUID onceHigh = UUID.randomUUID();
        UUID onlyMedium = UUID.randomUUID();
        List<Finding> findings = List.of(finding(twiceHigh, Severity.HIGH, 30),
                finding(twiceHigh, Severity.HIGH, 30), finding(onceHigh, Severity.HIGH, 30),
                finding(onlyMedium, Severity.MEDIUM, 15));

        assertEquals(2, scorer.countEntriesWithHighFinding(findings));
    }

    private static Finding finding(UUID entryId, Severity severity, int penalty) {
        return new Finding(entryId, "TEST", severity, penalty, "test finding");
    }
}
