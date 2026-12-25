package com.stephanianev.vault.ui;

import java.util.Optional;

import com.stephanianev.vault.domain.audit.AuditScorer;
import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.model.AuditReport;
import com.stephanianev.vault.domain.model.AuditReport.EntryFindings;
import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.service.AuditService;

/**
 * Runs the health audit and shows the vault score, then each entry with findings and its own
 * score, the lowest first. The findings are only shown, never saved.
 */
class AuditMenu {

    private final MenuConsole console;
    private final AuditService auditService;

    AuditMenu(MenuConsole console, AuditService auditService) {
        this.console = console;
        this.auditService = auditService;
    }

    /** Runs one audit and shows its result. A damaged vault file gives a message instead. */
    void run() {
        Optional<AuditReport> report;
        try {
            report = auditService.runAudit();
        } catch (TamperedDataException e) {
            console.println(MenuConsole.DAMAGED_VAULT_FILE);
            return;
        }
        if (report.isEmpty()) {
            console.println("No entries to audit.");
            return;
        }
        show(report.get());
    }

    private void show(AuditReport report) {
        console.println("");
        console.println("Health audit");
        console.println("Score:                       " + report.score() + " / "
                + AuditScorer.MAX_SCORE);
        console.println("Entries audited:             " + report.entryCount());
        console.println("Entries with a High finding: " + report.entriesWithHighFinding());

        if (report.findingsByEntry().isEmpty()) {
            console.println("No problems found.");
            return;
        }
        for (EntryFindings entry : report.findingsByEntry()) {
            console.println("");
            console.println(entry.title() + "   " + entry.score() + " / "
                    + AuditScorer.MAX_SCORE);
            for (Finding finding : entry.findings()) {
                console.println("  " + label(finding) + "  " + penalty(finding) + "  "
                        + finding.message());
            }
        }
    }

    /** "HIGH  " and "MEDIUM" have the same width, so the messages line up. */
    private String label(Finding finding) {
        return switch (finding.severity()) {
            case HIGH -> "HIGH  ";
            case MEDIUM -> "MEDIUM";
        };
    }

    /** For example " -15", always four characters wide, so the messages line up. */
    private String penalty(Finding finding) {
        return String.format("%4d", -finding.penalty());
    }
}
