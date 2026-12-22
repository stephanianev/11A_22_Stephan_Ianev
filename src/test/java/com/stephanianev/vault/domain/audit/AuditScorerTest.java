package com.stephanianev.vault.domain.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;

/** Checks the score rules of design plan 3.2 at their limits (CF2). */
class AuditScorerTest {

    private final AuditScorer scorer = new AuditScorer();

    // CF2: the safety net against dividing by zero.
    @Test
    void emptyVaultScores100() {
        assertEquals(100, scorer.score(List.of(), 0));
    }

    // CF2: 35 + 35 + 15 + 15 = 100 points lost.
    @Test
    void entryHitByAllFourChecksScoresZero() {
        UUID entry = UUID.randomUUID();
        List<Finding> findings = List.of(high(entry), high(entry), medium(entry), medium(entry));

        assertEquals(0, scorer.score(findings, 1));
    }

    // CF2: three High findings would be -5 without the floor.
    @Test
    void entryNeverGoesBelowZero() {
        UUID entry = UUID.randomUUID();
        List<Finding> findings = List.of(high(entry), high(entry), high(entry));

        // The flagged entry counts as 0, not -5, so the average is (0 + 100) / 2.
        assertEquals(50, scorer.score(findings, 2));
    }

    // CF2: (100 + 65) / 2 = 82.5, which rounds up to 83.
    @Test
    void averageIsRoundedHalfUp() {
        List<Finding> findings = List.of(high(UUID.randomUUID()));

        assertEquals(83, scorer.score(findings, 2));
    }

    // CF2: entries without findings count as 100: (85 + 100 + 100 + 100) / 4 = 96.25.
    @Test
    void entriesWithoutFindingsCountAs100() {
        List<Finding> findings = List.of(medium(UUID.randomUUID()));

        assertEquals(96, scorer.score(findings, 4));
    }

    // CF2: the High count counts entries, not findings.
    @Test
    void highCountCountsEntriesNotFindings() {
        UUID twiceHigh = UUID.randomUUID();
        UUID onceHigh = UUID.randomUUID();
        UUID onlyMedium = UUID.randomUUID();
        List<Finding> findings = List.of(high(twiceHigh), high(twiceHigh), high(onceHigh),
                medium(onlyMedium));

        assertEquals(2, scorer.countEntriesWithHighFinding(findings));
    }

    private static Finding high(UUID entryId) {
        return new Finding(entryId, "TEST", Severity.HIGH, "test finding");
    }

    private static Finding medium(UUID entryId) {
        return new Finding(entryId, "TEST", Severity.MEDIUM, "test finding");
    }
}
