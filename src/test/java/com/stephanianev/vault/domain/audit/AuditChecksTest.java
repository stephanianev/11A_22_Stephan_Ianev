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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.stephanianev.vault.domain.model.Finding;
import com.stephanianev.vault.domain.model.Severity;
import com.stephanianev.vault.domain.model.VaultEntry;

/**
 * Checks that each audit check flags exactly the right entries, at most once each (CF1), and
 * how many points each finding costs (audit rating CF2).
 *
 * <p>"Today" is fixed at 30 June 2026 in {@link AuditTestData}.
 */
class AuditChecksTest {

    private final WeakPasswordCheck weakCheck =
            new WeakPasswordCheck(new PasswordStrengthRules(Set.of()),
                    new PasswordStrengthEstimator(Set.of("password", "summer")));
    private final ReusedPasswordCheck reusedCheck = new ReusedPasswordCheck();
    private final SimilarPasswordCheck similarCheck = new SimilarPasswordCheck();
    private final OldPasswordCheck oldCheck = new OldPasswordCheck();
    private final UsernameInPasswordCheck usernameCheck = new UsernameInPasswordCheck();

    // --- Weak password ---

    // CF1: the finding says exactly why, and stays High however many rules are broken.
    // Audit rating CF2: a sequence of 5 digits has log2(10) + log2(5) = 5.6 bits of 70,
    // which is a strength of 8 and costs 92.
    @Test
    void weakPasswordGetsOneHighFindingNamingEveryBrokenRule() {
        VaultEntry pin = entry("Phone", "", "12345");

        List<Finding> findings = weakCheck.run(contextOf(pin));

        assertEquals(1, findings.size());
        Finding finding = findings.get(0);
        assertEquals(pin.id(), finding.entryId());
        assertEquals(Severity.HIGH, finding.severity());
        assertEquals("Weak password: shorter than 12 characters, fewer than 6 different "
                + "characters, only digits, contains a sequence such as abcd or 4321.",
                finding.message());
        assertEquals(92, finding.penalty());
    }

    // CF1: long lowercase passphrases pass.
    @Test
    void longPassphraseIsNotWeak() {
        VaultEntry passphrase = entry("Mail", "", "correct horse battery");

        assertTrue(weakCheck.run(contextOf(passphrase)).isEmpty());
    }

    // Audit rating CF1: no rule is broken, but the pieces make it easy to guess. It has
    // 11 + 7 = 18 bits, which is a strength of 26.
    @Test
    void predictablePasswordIsWeakEvenIfItBreaksNoRule() {
        VaultEntry shop = entry("Shop", "", "P@ssw0rd2024");

        Finding finding = weakCheck.run(contextOf(shop)).get(0);

        assertEquals(Severity.HIGH, finding.severity());
        assertEquals(74, finding.penalty());
        assertEquals("Weak password: contains a common word, contains a year.",
                finding.message());
    }

    // Audit rating CF2: 11 random characters have full strength, but still break a rule.
    @Test
    void brokenRuleCostsAtLeast35() {
        VaultEntry shop = entry("Shop", "", "kX9#mQ2$vLp");

        Finding finding = weakCheck.run(contextOf(shop)).get(0);

        assertEquals(Severity.HIGH, finding.severity());
        assertEquals(35, finding.penalty());
    }

    // Audit rating CF2: 11 bits for the word and 7 x 6.6 bits for the rest are 57 of 70 bits,
    // which is a strength of 81. From 70 on, a password that breaks no rule is only Medium.
    @Test
    void fairlyStrongPasswordIsOnlyMedium() {
        VaultEntry shop = entry("Shop", "", "Summerk#9vQ!x");

        Finding finding = weakCheck.run(contextOf(shop)).get(0);

        assertEquals(Severity.MEDIUM, finding.severity());
        assertEquals(19, finding.penalty());
    }

    // --- Reused password ---

    // Audit rating CF2: 30 for one other entry, 10 more for each further one, at most 50.
    @ParameterizedTest
    @CsvSource({"2, 30", "3, 40", "4, 50", "5, 50"})
    void reuseCostsMoreTheMoreEntriesShareThePassword(int sharingEntries, int penalty) {
        VaultEntry[] entries = new VaultEntry[sharingEntries];
        for (int i = 0; i < sharingEntries; i++) {
            entries[i] = entry("Entry " + i, "", STRONG_PASSWORD);
        }

        List<Finding> findings = reusedCheck.run(contextOf(entries));

        assertEquals(sharingEntries, findings.size());
        assertEquals(penalty, findings.get(0).penalty());
    }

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

    // --- Similar password ---

    // Audit rating CF5: only capitals and the ending differ. The unrelated entry is not named.
    @Test
    void passwordsWithTheSameCoreAreFlagged() {
        VaultEntry mail = entry("Mail", "", "Falcon#2023");
        VaultEntry shop = entry("Shop", "", "falcon#2024!");
        VaultEntry bank = entry("Bank", "", STRONG_PASSWORD);

        List<Finding> findings = similarCheck.run(contextOf(mail, shop, bank));

        assertEquals(2, findings.size());
        assertEquals(mail.id(), findings.get(0).entryId());
        assertEquals("Similar password: almost the same as for Shop.",
                findings.get(0).message());
        assertEquals(shop.id(), findings.get(1).entryId());
        assertEquals(Severity.MEDIUM, findings.get(0).severity());
        assertEquals(20, findings.get(0).penalty());
    }

    // Audit rating CF5: the reused check already reports identical passwords.
    @Test
    void identicalPasswordsAreNotCalledSimilar() {
        VaultEntry mail = entry("Mail", "", STRONG_PASSWORD);
        VaultEntry shop = entry("Shop", "", STRONG_PASSWORD);

        assertTrue(similarCheck.run(contextOf(mail, shop)).isEmpty());
    }

    // Audit rating CF5: "" and "abc" are too short to mean anything, "abcd" is long enough.
    @ParameterizedTest
    @CsvSource({"73920481, 11111111, 0", "abc#7391, abc!2604, 0", "abcd#7391, abcd!2604, 2"})
    void shortCoresAreIgnored(String password, String otherPassword, int findingCount) {
        VaultEntry mail = entry("Mail", "", password);
        VaultEntry shop = entry("Shop", "", otherPassword);

        assertEquals(findingCount, similarCheck.run(contextOf(mail, shop)).size());
    }

    // --- Old password ---

    // Audit rating CF2: Finance allows 90 days, so twice that is 180 days, on 1 January.
    @Test
    void passwordOverTwiceTheMaximumAgeCostsMore() {
        VaultEntry twiceTheAge = entry("Bank", "", STRONG_PASSWORD, FINANCE,
                Instant.parse("2026-01-01T12:00:00Z"));
        VaultEntry oneDayMore = entry("Broker", "", STRONG_PASSWORD, FINANCE,
                Instant.parse("2025-12-31T12:00:00Z"));

        List<Finding> findings = oldCheck.run(contextOf(twiceTheAge, oneDayMore));

        assertEquals(10, findings.get(0).penalty());
        assertEquals(20, findings.get(1).penalty());
    }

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
