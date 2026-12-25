package com.stephanianev.vault.domain.model;

import java.util.UUID;

/**
 * One problem the audit found with one entry. Findings are shown on screen only and never
 * saved.
 *
 * @param entryId   the entry the problem is about
 * @param checkType which check found it, for example "WEAK_PASSWORD"; a String and not an
 *                  enum, so a new check adds a class without changing an existing type
 * @param severity  how serious it is
 * @param penalty   how many points of its score the entry loses, from 1 to 100
 * @param message   what is wrong, for the user; it never contains a password
 */
public record Finding(UUID entryId, String checkType, Severity severity, int penalty,
        String message) {
}
