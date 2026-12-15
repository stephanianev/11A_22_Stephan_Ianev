package com.stephanianev.vault.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** Checks which dates an edit changes (CF2) and that an entry prints only its id (CF1). */
class VaultEntryTest {

    private static final Category GENERAL = new Category(Category.GENERAL_ID, "General", 365);
    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    // Three different dates, so a test fails if an edit mixes them up.
    private static final Instant CREATED_AT = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant PASSWORD_CHANGED_AT = Instant.parse("2026-02-01T10:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-03-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final VaultEntry entry = new VaultEntry(
            ID, detailsWith("Email", "old-password"), CREATED_AT, UPDATED_AT, PASSWORD_CHANGED_AT);

    // CF1
    @Test
    void toStringPrintsOnlyTheId() {
        assertEquals("VaultEntry[id=11111111-2222-3333-4444-555555555555]", entry.toString());
    }

    // CF2
    @Test
    void editWithTheSamePasswordKeepsThePasswordChangedDate() {
        EntryDetails newTitle = detailsWith("Work email", "old-password");

        VaultEntry edited = entry.edit(newTitle, NOW);

        assertEquals(new VaultEntry(ID, newTitle, CREATED_AT, NOW, PASSWORD_CHANGED_AT), edited);
    }

    // CF2
    @Test
    void editWithANewPasswordMovesThePasswordChangedDate() {
        EntryDetails newPassword = detailsWith("Email", "new-password");

        VaultEntry edited = entry.edit(newPassword, NOW);

        assertEquals(new VaultEntry(ID, newPassword, CREATED_AT, NOW, NOW), edited);
    }

    // CF2: passwords are case-sensitive, so a change of case is a new password.
    @Test
    void editThatChangesOnlyTheCaseOfThePasswordMovesThePasswordChangedDate() {
        VaultEntry edited = entry.edit(detailsWith("Email", "OLD-password"), NOW);

        assertEquals(NOW, edited.passwordChangedAt());
    }

    private EntryDetails detailsWith(String title, String password) {
        return new EntryDetails(title, "https://example.com", "user", password, "", GENERAL);
    }
}
