package com.stephanianev.vault.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;

/**
 * Checks that the bundled list of common passwords is really used (CF2).
 *
 * <p>This is the only test that depends on the real file. A short password such as
 * "123456" would prove nothing, because it is weak even without the list.
 */
class AppConfigTest {

    @Test
    void longCommonPasswordFromTheBundledListIsWeak() {
        PasswordStrengthRules rules = new AppConfig().passwordStrengthRules();

        assertTrue(rules.isWeak("passwordpassword".toCharArray()));
    }
}
