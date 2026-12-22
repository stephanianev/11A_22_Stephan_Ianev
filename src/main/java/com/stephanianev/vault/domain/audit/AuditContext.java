package com.stephanianev.vault.domain.audit;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Everything a check may look at. Checks get it handed in, so no check reads the database or
 * the system clock, and tests can use any entries and any date.
 *
 * @param entries the decrypted entries; each carries its category with its maximum age
 * @param today   today's date in {@link #TIME_ZONE}
 */
public record AuditContext(List<VaultEntry> entries, LocalDate today) {

    /**
     * The time zone of every date in the audit. It is the zone of the app's clock, so
     * "today" and the dates of the entries are counted the same way.
     */
    public static final ZoneId TIME_ZONE = ZoneOffset.UTC;
}
