package com.stephanianev.vault.domain.audit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Flags every entry whose password is also used by another entry.
 *
 * <p>Passwords are compared exactly, letter case included, and only in memory: they are
 * never stored or hashed for this.
 */
public class ReusedPasswordCheck implements PasswordCheck {

    public static final String CHECK_TYPE = "REUSED_PASSWORD";

    @Override
    public List<Finding> run(AuditContext context) {
        List<Finding> findings = new ArrayList<>();
        for (List<VaultEntry> sharingEntries : groupByPassword(context.entries())) {
            if (sharingEntries.size() > 1) {
                addOneFindingPerEntry(sharingEntries, findings);
            }
        }
        return findings;
    }

    /**
     * Puts entries with the same password into one group. A LinkedHashMap keeps the groups,
     * and the entries inside them, in the order of the entry list.
     */
    private List<List<VaultEntry>> groupByPassword(List<VaultEntry> entries) {
        Map<String, List<VaultEntry>> groups = new LinkedHashMap<>();
        for (VaultEntry entry : entries) {
            String password = entry.details().password();
            groups.computeIfAbsent(password, key -> new ArrayList<>()).add(entry);
        }
        return new ArrayList<>(groups.values());
    }

    /** Each finding names the other entries, so the user knows which ones to change. */
    private void addOneFindingPerEntry(List<VaultEntry> sharingEntries, List<Finding> findings) {
        for (VaultEntry entry : sharingEntries) {
            List<String> otherTitles = new ArrayList<>();
            for (VaultEntry other : sharingEntries) {
                if (!other.id().equals(entry.id())) {
                    otherTitles.add(other.details().title());
                }
            }
            String message = "Reused password: also used for " + String.join(", ", otherTitles)
                    + ".";
            findings.add(new Finding(entry.id(), CHECK_TYPE, Severity.HIGH, message));
        }
    }
}
