package com.stephanianev.vault;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

import com.stephanianev.vault.ui.ConsoleApp;
import com.stephanianev.vault.ui.ConsoleIO;
import com.stephanianev.vault.ui.TerminalConsoleIO;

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

    /** The exit code when there is no terminal to read passwords from. */
    private static final int EXIT_CODE_NO_TERMINAL = 1;

    /**
     * Checks for a terminal first, then starts Spring and runs the menus.
     *
     * <p>The terminal is checked before Spring starts, so without one the app stops at once
     * and does not create or open the vault file.
     *
     * @param args command-line settings, for example {@code --vault.db-path=...}
     */
    public static void main(String[] args) {
        ConsoleIO io;
        try {
            io = new TerminalConsoleIO(System.console());
        } catch (IllegalStateException noTerminal) {
            System.err.println(noTerminal.getMessage());
            System.exit(EXIT_CODE_NO_TERMINAL);
            // Never reached. Without it, the compiler would say io might not be set below.
            return;
        }

        // Closing the context also closes the database, so H2 writes and unlocks the file.
        try (ConfigurableApplicationContext context =
                SpringApplication.run(VaultApplication.class, args)) {
            context.getBean(ConsoleApp.class).run(io);
        }
    }
}
