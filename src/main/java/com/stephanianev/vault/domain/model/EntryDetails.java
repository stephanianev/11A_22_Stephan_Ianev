package com.stephanianev.vault.domain.model;

/**
 * What the user fills in for one entry, already checked against the input rules.
 *
 * <p>An optional field that was left out is an empty string, never {@code null}. Empty
 * fields are encrypted like any other, so no column is ever NULL. Their length in the vault
 * file still shows that they are empty (docs/database.md, decision D7).
 *
 * @param title    required; a title of only spaces counts as missing
 * @param url      optional
 * @param username optional
 * @param password required; stored exactly as typed, also when it contains spaces
 * @param notes    optional; may be longer than the other fields
 * @param category required
 */
public record EntryDetails(
        String title,
        String url,
        String username,
        String password,
        String notes,
        Category category) {

    /**
     * The longest allowed title, URL, username and password, in characters.
     * The encrypted columns are sized for these limits (docs/database.md, section 4.3), so
     * raising one also needs a database migration.
     */
    public static final int MAX_FIELD_LENGTH = 500;

    /** The longest allowed notes, in characters. */
    public static final int MAX_NOTES_LENGTH = 4_000;

    /**
     * Checks every field, so details that break a rule can never exist.
     *
     * @throws IllegalArgumentException if a required field is missing or a field is too long;
     *                                  the message names the field but never shows its value
     */
    public EntryDetails {
        requireTextUpTo(MAX_FIELD_LENGTH, "Title", title);
        requireTextUpTo(MAX_FIELD_LENGTH, "URL", url);
        requireTextUpTo(MAX_FIELD_LENGTH, "Username", username);
        requireTextUpTo(MAX_FIELD_LENGTH, "Password", password);
        requireTextUpTo(MAX_NOTES_LENGTH, "Notes", notes);

        if (title.isBlank()) {
            throw new IllegalArgumentException("Title is required");
        }
        // isEmpty, not isBlank: a password of only spaces is weak, but it is a real password.
        if (password.isEmpty()) {
            throw new IllegalArgumentException("Password is required");
        }
        if (category == null) {
            throw new IllegalArgumentException("Category is required");
        }
    }

    /** Static because it runs inside the constructor, before the object is complete. */
    private static void requireTextUpTo(int maxLength, String fieldName, String value) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }
        if (value.length() > maxLength) {
            throw new IllegalArgumentException(
                    fieldName + " must be at most " + maxLength + " characters long");
        }
    }

    /**
     * Hides every value. The version Java generates for a record prints all fields, so one
     * log line or error message would reveal the password.
     */
    @Override
    public String toString() {
        return "EntryDetails[hidden]";
    }
}
