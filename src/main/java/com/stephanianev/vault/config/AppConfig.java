package com.stephanianev.vault.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;

/**
 * Creates the domain objects as Spring beans. Domain classes carry no Spring annotations,
 * so Spring cannot find them by itself.
 */
@Configuration
public class AppConfig {

    /** One password per line; common-passwords-LICENSE.txt says where the list comes from. */
    private static final String COMMON_PASSWORDS_FILE = "common-passwords.txt";

    /**
     * @return the strength rules with the bundled list of common passwords
     */
    @Bean
    public PasswordStrengthRules passwordStrengthRules() {
        return new PasswordStrengthRules(readCommonPasswords());
    }

    /**
     * Reads the bundled list. A missing or empty list stops the app from starting, because
     * otherwise common passwords would be accepted without anyone noticing.
     */
    private Set<String> readCommonPasswords() {
        Set<String> passwords;
        try {
            String content = new ClassPathResource(COMMON_PASSWORDS_FILE)
                    .getContentAsString(StandardCharsets.UTF_8);
            passwords = content.lines()
                    .filter(line -> !line.isBlank())
                    .collect(Collectors.toSet());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + COMMON_PASSWORDS_FILE, e);
        }
        if (passwords.isEmpty()) {
            throw new IllegalStateException(COMMON_PASSWORDS_FILE + " is empty");
        }
        return passwords;
    }
}
