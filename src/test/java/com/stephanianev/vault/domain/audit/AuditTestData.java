package com.stephanianev.vault.domain.audit;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.domain.model.VaultEntry;

/** Builds entries and contexts for the audit tests, with a fixed "today". */
final class AuditTestData {

    static final Category GENERAL = new Category(Category.GENERAL_ID, "General", 365);
    static final Category FINANCE = new Category(3, "Finance", 90);

    static final LocalDate TODAY = LocalDate.of(2026, 6, 30);

    /** A strong password that no check flags on its own. */
    static final String STRONG_PASSWORD = "Tq7#vLm2@xRw9!pZ";

    /** Recent enough for every category. */
    private static final Instant RECENTLY = Instant.parse("2026-06-29T12:00:00Z");

    private AuditTestData() {
    }

    static VaultEntry entry(String title, String username, String password) {
        return entry(title, username, password, GENERAL, RECENTLY);
    }

    static VaultEntry entry(String title, String username, String password, Category category,
            Instant passwordChangedAt) {
        EntryDetails details = new EntryDetails(title, "", username, password, "", category);
        return new VaultEntry(UUID.randomUUID(), details, passwordChangedAt, passwordChangedAt,
                passwordChangedAt);
    }

    static AuditContext contextOf(VaultEntry... entries) {
        return new AuditContext(List.of(entries), TODAY);
    }
}
