package com.stephanianev.vault.domain.model;

/**
 * A group of entries, for example "Work", with one maximum password age for all of them.
 *
 * @param id                 the database id
 * @param name               the name shown to the user; stored in plain text
 * @param maxPasswordAgeDays how old a password in this category may get before the audit flags it
 */
public record Category(long id, String name, int maxPasswordAgeDays) {

    /**
     * The id of the General category, which is the default for new entries.
     * It is fixed by the migration V2__seed_categories.sql.
     */
    public static final long GENERAL_ID = 1;
}
