package com.stephanianev.vault;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Starts the password vault.
 *
 * <p>This class sits in the root package on purpose. Spring Boot looks for components,
 * JPA entities and Spring Data repositories only in this package and the packages below
 * it, and {@code @DataJpaTest} finds this class by searching upward from the test's own
 * package. From here both reach every layer without extra configuration.
 */
@SpringBootApplication
public class VaultApplication {

    public static void main(String[] args) {
        SpringApplication.run(VaultApplication.class, args);
    }
}
