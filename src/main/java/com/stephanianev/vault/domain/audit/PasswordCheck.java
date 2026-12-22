package com.stephanianev.vault.domain.audit;

import java.util.List;

import com.stephanianev.vault.domain.model.Finding;

/**
 * One rule of the health audit (Strategy pattern). Each rule is its own class, so adding a
 * rule means adding a class, and the code that runs the checks never changes.
 */
public interface PasswordCheck {

    /**
     * Checks every entry in the context.
     *
     * @param context the entries and today's date
     * @return at most one finding per entry; an empty list if nothing is wrong
     */
    List<Finding> run(AuditContext context);
}
