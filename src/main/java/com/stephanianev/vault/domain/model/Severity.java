package com.stephanianev.vault.domain.model;

/**
 * How serious an audit finding is. How many points each one costs is decided by
 * {@link com.stephanianev.vault.domain.audit.AuditScorer}.
 */
public enum Severity {
    HIGH,
    MEDIUM
}
