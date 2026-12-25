package com.stephanianev.vault.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;

import com.stephanianev.vault.domain.audit.AuditScorer;
import com.stephanianev.vault.domain.audit.OldPasswordCheck;
import com.stephanianev.vault.domain.audit.PasswordStrengthEstimator;
import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.audit.ReusedPasswordCheck;
import com.stephanianev.vault.domain.audit.SimilarPasswordCheck;
import com.stephanianev.vault.domain.audit.UsernameInPasswordCheck;
import com.stephanianev.vault.domain.audit.WeakPasswordCheck;
import com.stephanianev.vault.domain.generator.PasswordGenerator;

/**
 * Creates the domain objects and the clock as Spring beans. Domain classes carry no Spring
 * annotations, so Spring cannot find them by itself.
 */
@Configuration
public class AppConfig {

    /** One password per line; common-passwords-LICENSE.txt says where the list comes from. */
    private static final String COMMON_PASSWORDS_FILE = "common-passwords.txt";

    /** One word per line, from the same source. */
    private static final String COMMON_WORDS_FILE = "common-words.txt";

    /**
     * @return the strength rules with the bundled list of common passwords
     */
    @Bean
    public PasswordStrengthRules passwordStrengthRules() {
        return new PasswordStrengthRules(readLines(COMMON_PASSWORDS_FILE));
    }

    /**
     * The estimator gets the common passwords as words too. Otherwise one such as
     * "1q2w3e4r5t6y7u8i" would look like random characters to it.
     *
     * @return the estimator with both bundled lists
     */
    @Bean
    public PasswordStrengthEstimator passwordStrengthEstimator() {
        Set<String> words = new HashSet<>(readLines(COMMON_WORDS_FILE));
        words.addAll(readLines(COMMON_PASSWORDS_FILE));
        return new PasswordStrengthEstimator(words);
    }

    // The five audit checks. Spring hands every PasswordCheck bean to AuditService as a
    // list, so a new check needs only its class and one method here. @Order fixes the
    // order of that list, which is the order an entry's findings are shown in.

    @Bean
    @Order(1)
    public WeakPasswordCheck weakPasswordCheck(PasswordStrengthRules rules,
            PasswordStrengthEstimator estimator) {
        return new WeakPasswordCheck(rules, estimator);
    }

    @Bean
    @Order(2)
    public ReusedPasswordCheck reusedPasswordCheck() {
        return new ReusedPasswordCheck();
    }

    @Bean
    @Order(3)
    public SimilarPasswordCheck similarPasswordCheck() {
        return new SimilarPasswordCheck();
    }

    @Bean
    @Order(4)
    public OldPasswordCheck oldPasswordCheck() {
        return new OldPasswordCheck();
    }

    @Bean
    @Order(5)
    public UsernameInPasswordCheck usernameInPasswordCheck() {
        return new UsernameInPasswordCheck();
    }

    @Bean
    public AuditScorer auditScorer() {
        return new AuditScorer();
    }

    /**
     * @return the generator, with the same strength rules as the audit, so it never makes a
     *         password that breaks one
     */
    @Bean
    public PasswordGenerator passwordGenerator(PasswordStrengthRules rules) {
        return new PasswordGenerator(rules);
    }

    /**
     * The clock that services read the current time from. Tests pass their own fixed clock
     * instead, so they can check the dates that get stored.
     *
     * @return the system clock in UTC
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Reads a bundled list. A missing or empty list stops the app from starting, because
     * otherwise common passwords would be accepted without anyone noticing.
     */
    private Set<String> readLines(String fileName) {
        Set<String> lines;
        try {
            String content = new ClassPathResource(fileName)
                    .getContentAsString(StandardCharsets.UTF_8);
            lines = content.lines()
                    .filter(line -> !line.isBlank())
                    .collect(Collectors.toSet());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + fileName, e);
        }
        if (lines.isEmpty()) {
            throw new IllegalStateException(fileName + " is empty");
        }
        return lines;
    }
}
