package com.stephanianev.vault.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.stephanianev.vault.domain.audit.AuditContext;
import com.stephanianev.vault.domain.audit.AuditScorer;
import com.stephanianev.vault.domain.audit.PasswordCheck;
import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.exception.VaultLockedException;
import com.stephanianev.vault.domain.model.AuditReport;
import com.stephanianev.vault.domain.model.AuditReport.EntryFindings;
import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Runs the health audit: every registered check over the decrypted entries, then the score.
 *
 * <p>Nothing is saved, and the decrypted entries are let go when the call ends (design plan
 * 7.5). The checks come in as a list, so adding a check never changes this class.
 */
@Service
public class AuditService {

    private final EntryService entryService;
    private final List<PasswordCheck> checks;
    private final AuditScorer scorer;
    private final Clock clock;

    /**
     * @param entryService loads the entries; it also checks that the vault is unlocked and
     *                     sorts them by title, the order of entries with equal scores
     * @param checks       every check to run, in the order their findings should be shown
     * @param scorer       turns the findings into scores
     * @param clock        gives today's date
     */
    public AuditService(EntryService entryService, List<PasswordCheck> checks,
            AuditScorer scorer, Clock clock) {
        this.entryService = entryService;
        this.checks = checks;
        this.scorer = scorer;
        this.clock = clock;
    }

    /**
     * Audits every entry.
     *
     * @return the report, or empty if the vault has no entries to audit
     * @throws VaultLockedException  if the vault is locked
     * @throws TamperedDataException if an entry is damaged
     */
    public Optional<AuditReport> runAudit() {
        List<VaultEntry> entries = entryService.findAll();
        if (entries.isEmpty()) {
            return Optional.empty();
        }
        LocalDate today = LocalDate.ofInstant(clock.instant(), AuditContext.TIME_ZONE);
        AuditContext context = new AuditContext(entries, today);

        // Check by check, so each entry's findings keep the order of the checks.
        List<Finding> findings = new ArrayList<>();
        for (PasswordCheck check : checks) {
            findings.addAll(check.run(context));
        }
        return Optional.of(createReport(entries, findings));
    }

    /** Scores every entry, but lists only those that have findings. */
    private AuditReport createReport(List<VaultEntry> entries, List<Finding> findings) {
        List<Integer> entryScores = new ArrayList<>();
        List<EntryFindings> entriesWithFindings = new ArrayList<>();
        for (VaultEntry entry : entries) {
            List<Finding> findingsOfEntry = findingsOf(entry, findings);
            int entryScore = scorer.scoreEntry(findingsOfEntry);
            entryScores.add(entryScore);
            if (!findingsOfEntry.isEmpty()) {
                entriesWithFindings.add(new EntryFindings(entry.details().title(), entryScore,
                        findingsOfEntry));
            }
        }
        // The worst entry comes first, because it should be fixed first. Sorting a list keeps
        // the order of equal elements, so entries with the same score stay sorted by title.
        entriesWithFindings.sort(Comparator.comparingInt(EntryFindings::score));

        return new AuditReport(scorer.scoreVault(entryScores), entries.size(),
                scorer.countEntriesWithHighFinding(findings), entriesWithFindings);
    }

    private List<Finding> findingsOf(VaultEntry entry, List<Finding> findings) {
        List<Finding> findingsOfEntry = new ArrayList<>();
        for (Finding finding : findings) {
            if (finding.entryId().equals(entry.id())) {
                findingsOfEntry.add(finding);
            }
        }
        return findingsOfEntry;
    }
}
