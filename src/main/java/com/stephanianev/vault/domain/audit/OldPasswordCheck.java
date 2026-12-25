package com.stephanianev.vault.domain.audit;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Flags passwords that are older than their own category allows.
 *
 * <p>Age is counted in calendar days in {@link AuditContext#TIME_ZONE}. A password is old
 * once its age is more than the category's maximum: with 90 days allowed, day 90 is still
 * fine and day 91 is flagged. This is done in Java and not in a database query, because the
 * maximum differs per category.
 *
 * <p>A password more than twice as old as allowed costs more points.
 */
public class OldPasswordCheck implements PasswordCheck {

    public static final String CHECK_TYPE = "OLD_PASSWORD";

    private static final int PENALTY = 10;
    private static final int VERY_OLD_PENALTY = 20;

    @Override
    public List<Finding> run(AuditContext context) {
        List<Finding> findings = new ArrayList<>();
        for (VaultEntry entry : context.entries()) {
            long ageInDays = ageInDays(entry, context.today());
            Category category = entry.details().category();
            if (ageInDays > category.maxPasswordAgeDays()) {
                String message = "Old password: changed " + ageInDays + " days ago, but "
                        + category.name() + " allows " + category.maxPasswordAgeDays()
                        + " days.";
                findings.add(new Finding(entry.id(), CHECK_TYPE, Severity.MEDIUM,
                        penalty(ageInDays, category.maxPasswordAgeDays()), message));
            }
        }
        return findings;
    }

    private int penalty(long ageInDays, int maxAgeDays) {
        // 2L makes this a long calculation, because twice a huge maximum does not fit an int.
        boolean isVeryOld = ageInDays > 2L * maxAgeDays;
        return isVeryOld ? VERY_OLD_PENALTY : PENALTY;
    }

    private long ageInDays(VaultEntry entry, LocalDate today) {
        LocalDate changedOn =
                LocalDate.ofInstant(entry.passwordChangedAt(), AuditContext.TIME_ZONE);
        return ChronoUnit.DAYS.between(changedOn, today);
    }
}
