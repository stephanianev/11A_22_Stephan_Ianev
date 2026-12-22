package com.stephanianev.vault.domain.model;

import java.util.List;

/**
 * The result of one health audit.
 *
 * @param score                  the vault score, from 0 to 100
 * @param entryCount             how many entries were audited
 * @param entriesWithHighFinding how many entries have at least one High finding; shown
 *                               because an average can hide one serious problem
 * @param findingsByEntry        the entries that have findings, each with its findings
 */
public record AuditReport(int score, int entryCount, int entriesWithHighFinding,
        List<EntryFindings> findingsByEntry) {

    /**
     * The findings of one entry, with its title so the user knows which entry is meant.
     *
     * @param title    the entry's title
     * @param findings at least one finding
     */
    public record EntryFindings(String title, List<Finding> findings) {
    }
}
