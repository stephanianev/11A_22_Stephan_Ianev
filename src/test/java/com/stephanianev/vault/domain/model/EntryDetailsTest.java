package com.stephanianev.vault.domain.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Checks the input rules for an entry (CF3) and that its values are never printed (CF1). */
class EntryDetailsTest {

    private static final Category GENERAL = new Category(Category.GENERAL_ID, "General", 365);

    /** The limits from docs/database.md, written out so that changing one by mistake fails here. */
    private static final int FIELD_LIMIT = 500;
    private static final int NOTES_LIMIT = 4_000;

    // CF1
    @Test
    void toStringShowsNoFieldValues() {
        EntryDetails details = new EntryDetails(
                "my-title", "my-url", "my-username", "my-password", "my-notes", GENERAL);

        String printed = details.toString();

        assertFalse(printed.contains("my-"), printed);
    }

    // CF3
    @Test
    void optionalFieldsMayBeEmpty() {
        assertDoesNotThrow(() -> new EntryDetails("Email", "", "", "secret", "", GENERAL));
    }

    // CF3
    @Test
    void missingTitleIsRejected() {
        assertRejected("Title is required", "", "", "", "secret", "");
        assertRejected("Title is required", "   ", "", "", "secret", "");
    }

    // CF3
    @Test
    void missingPasswordIsRejected() {
        assertRejected("Password is required", "Email", "", "", "", "");
    }

    // CF3: unlike a title, a password of only spaces is a real password, so it is accepted.
    @Test
    void passwordOfOnlySpacesIsAccepted() {
        assertDoesNotThrow(() -> new EntryDetails("Email", "", "", "   ", "", GENERAL));
    }

    // CF3
    @Test
    void fieldsExactlyAtTheirLimitAreAccepted() {
        String longestField = "x".repeat(FIELD_LIMIT);
        String longestNotes = "x".repeat(NOTES_LIMIT);

        assertDoesNotThrow(() -> new EntryDetails(
                longestField, longestField, longestField, longestField, longestNotes, GENERAL));
    }

    // CF3: comparing the whole message also proves that it does not contain the value.
    @Test
    void fieldsOneCharacterOverTheirLimitAreRejected() {
        String tooLong = "x".repeat(FIELD_LIMIT + 1);
        String tooLongNotes = "x".repeat(NOTES_LIMIT + 1);

        assertRejected("Title must be at most 500 characters long", tooLong, "", "", "secret", "");
        assertRejected("URL must be at most 500 characters long", "Email", tooLong, "", "secret", "");
        assertRejected("Username must be at most 500 characters long", "Email", "", tooLong, "secret", "");
        assertRejected("Password must be at most 500 characters long", "Email", "", "", tooLong, "");
        assertRejected("Notes must be at most 4000 characters long", "Email", "", "", "secret", tooLongNotes);
    }

    private void assertRejected(String expectedMessage, String title, String url,
            String username, String password, String notes) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new EntryDetails(title, url, username, password, notes, GENERAL));

        assertEquals(expectedMessage, error.getMessage());
    }
}
