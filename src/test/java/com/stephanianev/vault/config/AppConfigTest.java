package com.stephanianev.vault.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.PasswordStrengthEstimator;
import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.audit.PredictablePiece;

/**
 * Checks that the bundled lists of common passwords and words are really used (CF2).
 *
 * <p>This is the only test that depends on the real files. A short password such as
 * "123456" would prove nothing, because it is weak even without the list.
 */
class AppConfigTest {

    @Test
    void longCommonPasswordFromTheBundledListIsWeak() {
        PasswordStrengthRules rules = new AppConfig().passwordStrengthRules();

        assertTrue(rules.isWeak("passwordpassword".toCharArray()));
    }

    // Audit rating CF1: one password from each bundled list. The second one would look random
    // without the list.
    @Test
    void estimatorUsesBothBundledLists() {
        PasswordStrengthEstimator estimator = new AppConfig().passwordStrengthEstimator();
        Set<PredictablePiece> commonWord = Set.of(PredictablePiece.COMMON_WORD);

        assertEquals(commonWord, estimator.estimate("dragon").pieces());
        assertEquals(commonWord, estimator.estimate("1q2w3e4r5t6y7u8i").pieces());
    }
}
