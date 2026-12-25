package com.stephanianev.vault.domain.model;

/**
 * How serious an audit finding is. How many points it costs is decided by the check that finds
 * it, see {@link Finding#penalty()}.
 */
public enum Severity {
    HIGH,
    MEDIUM
}
