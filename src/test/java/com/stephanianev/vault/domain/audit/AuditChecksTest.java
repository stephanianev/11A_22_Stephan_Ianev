package com.stephanianev.vault.domain.audit;

import static com.stephanianev.vault.domain.audit.AuditTestData.FINANCE;
import static com.stephanianev.vault.domain.audit.AuditTestData.GENERAL;
import static com.stephanianev.vault.domain.audit.AuditTestData.STRONG_PASSWORD;
import static com.stephanianev.vault.domain.audit.AuditTestData.contextOf;
import static com.stephanianev.vault.domain.audit.AuditTestData.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Checks that each audit check flags exactly the right entries, at most once each (CF1).
 * "Today" is fixed at 30 June 2026 in {@link AuditTestData}.
 */
class AuditChecksTest {

    private final WeakPasswordCheck weakCheck =
            new WeakPasswordCheck(new PasswordStrengthRules(Set.of()));
    private final ReusedPasswordCheck reusedCheck = new ReusedPasswordCheck();
    private final OldPasswordCheck oldCheck = new OldPasswordCheck();
    private final UsernameInPasswordCheck usernameCheck = new UsernameInPasswordCheck();

    // --- Weak password ---

    // CF1: the finding says exactly why, and stays High however many rules are broken.
    @Test
    void weakPasswordGetsOneHighFindingNamingEveryBrokenRule() {
        VaultEntry pin = entry("Phone", "", "12345");

        List<Finding> findings = weakCheck.run(contextOf(pin));

        assertEquals(1, findings.size());
        Finding finding = findings.get(0);
        assertEquals(pin.id(), finding.entryId());
        assertEquals(Severity.HIGH, finding.severity());
        assertEquals("Weak password: shorter than 12 characters, fewer than 6 different "
                + "characters, only digits.", finding.message());
    }

    // CF1: long lowercase passphrases pass.
    @Test
    void longPassphraseIsNotWeak() {
        VaultEntry passphrase = entry("Mail", "", "correct horse battery");

        assertTrue(weakCheck.run(contextOf(passphrase)).isEmpty());
    }

    // --- Reused password ---

    // CF1: both sharing entries are flagged and name each other; the third is not.
    @Test
    void everyEntrySharingAPasswordIsFlagged() {
        VaultEntry mail = entry("Mail", "", STRONG_PASSWORD);
        VaultEntry shop = entry("Shop", "", STRONG_PASSWORD);
        VaultEntry bank = entry("Bank", "", "Another#Strong9Pass");

        List<Finding> findings = reusedCheck.run(contextOf(mail, shop, bank));

        assertEquals(2, findings.size());
        assertEquals(mail.id(), findings.get(0).entryId());
        assertEquals("Reused password: also used for Shop.", findings.get(0).message());
        assertEquals(shop.id(), findings.get(1).entryId());
        assertEquals("Reused password: also used for Mail.", findings.get(1).message());
        assertEquals(Severity.HIGH, findings.get(0).severity());
    }

    // CF1: one finding per entry, even when three entries share a password.
    @Test
    void threeSharingEntriesGetOneFindingEach() {
        VaultEntry mail = entry("Mail", "", STRONG_PASSWORD);
        VaultEntry shop = entry("Shop", "", STRONG_PASSWORD);
        VaultEntry bank = entry("Bank", "", STRONG_PASSWORD);

        List<Finding> findings = reusedCheck.run(contextOf(mail, shop, bank));

        assertEquals(3, findings.size());
        assertEquals("Reused password: also used for Shop, Bank.", findings.get(0).message());
    }

    // CF1: comparison is exact, letter case included.
    @Test
    void passwordsDifferingOnlyInCaseAreNotReuse() {
        VaultEntry mail = entry("Mail", "", STRONG_PASSWORD);
        VaultEntry shop = entry("Shop", "", STRONG_PASSWORD.toLowerCase());

        assertTrue(reusedCheck.run(contextOf(mail, shop)).isEmpty());
    }

    // --- Old password ---

    // CF1: Finance allows 90 days. Today is 30 June, so 1 April is day 90 and 31 March is
    // day 91. The times are just before midnight to show that calendar days count.
    @Test
    void passwordIsOldOnlyAfterItsMaximumAge() {
        VaultEntry dayNinety = entry("Bank", "", STRONG_PASSWORD, FINANCE,
                Instant.parse("2026-04-01T23:59:59Z"));
        VaultEntry dayNinetyOne = entry("Broker", "", STRONG_PASSWORD, FINANCE,
                Instant.parse("2026-03-31T23:59:59Z"));

        List<Finding> findings = oldCheck.run(contextOf(dayNinety, dayNinetyOne));

        assertEquals(1, findings.size());
        assertEquals(dayNinetyOne.id(), findings.get(0).entryId());
        assertEquals(Severity.MEDIUM, findings.get(0).severity());
        assertEquals("Old password: changed 91 days ago, but Finance allows 90 days.",
                findings.get(0).message());
    }

    // CF1: each entry is measured against its own category.
    @Test
    void sameAgeIsFineInACategoryThatAllowsMore() {
        VaultEntry general = entry("Forum", "", STRONG_PASSWORD, GENERAL,
                Instant.parse("2026-03-31T12:00:00Z"));

        assertTrue(oldCheck.run(contextOf(general)).isEmpty());
    }

    // --- Username or title in password ---

    // CF1: letter case is ignored.
    @Test
    void usernameInsideThePasswordIsFlaggedIgnoringCase() {
        VaultEntry mail = entry("Mail", "steph", "Xy#STEPH2024!long");

        List<Finding> findings = usernameCheck.run(contextOf(mail));

        assertEquals(1, findings.size());
        assertEquals(Severity.MEDIUM, findings.get(0).severity());
        assertEquals("The password contains its username.", findings.get(0).message());
    }

    // CF1: one finding even when both match.
    @Test
    void usernameAndTitleTogetherGiveOneFinding() {
        VaultEntry mail = entry("Gmail", "steph", "gmail-steph-2024");

        List<Finding> findings = usernameCheck.run(contextOf(mail));

        assertEquals(1, findings.size());
        assertEquals("The password contains its username and its title.",
                findings.get(0).message());
    }

    // CF1: values shorter than 3 characters, the empty username included, are ignored.
    @Test
    void shortUsernameAndTitleAreIgnored() {
        VaultEntry shortValues = entry("TV", "jo", "my-jo-tv-Password-9");
        VaultEntry noUsername = entry("Phone", "", STRONG_PASSWORD);

        assertTrue(usernameCheck.run(contextOf(shortValues, noUsername)).isEmpty());
    }

    // CF1: exactly 3 characters is the shortest value that is checked.
    @Test
    void threeCharacterUsernameIsChecked() {
        VaultEntry forum = entry("Forum", "bob", "Xy#bob-2024!long");

        List<Finding> findings = usernameCheck.run(contextOf(forum));

        assertEquals(1, findings.size());
        assertEquals("The password contains its username.", findings.get(0).message());
    }
}
