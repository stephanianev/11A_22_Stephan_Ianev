package com.stephanianev.vault.config;

import java.sql.SQLException;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Explains the two database errors a user can cause when starting the app. Without it, Spring
 * Boot prints about 100 lines of technical details.
 *
 * <p>Spring Boot asks this class when the app fails to start. It finds it through the file
 * {@code META-INF/spring.factories}, because at that moment there are no beans yet.
 */
public class DatabaseFailureAnalyzer extends AbstractFailureAnalyzer<SQLException> {

    // H2's own error numbers (org.h2.api.ErrorCode).
    private static final int VAULT_ALREADY_OPEN = 90020;
    private static final int PATH_WITHOUT_FOLDER = 90011;

    /**
     * @param rootFailure the error that stopped the app
     * @param cause       the database error inside it
     * @return the explanation, or {@code null} for any other error, which Spring Boot then
     *         prints with all its details
     */
    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, SQLException cause) {
        return switch (cause.getErrorCode()) {
            case VAULT_ALREADY_OPEN -> new FailureAnalysis(
                    "The vault is already open in another window.",
                    "Close the other copy of the app, then start it again.", cause);
            case PATH_WITHOUT_FOLDER -> new FailureAnalysis(
                    "The setting vault.db-path is only a name, without a folder.",
                    "Use a full path, or one that starts with ./ or ~/, for example "
                            + "--vault.db-path=./my-vault", cause);
            default -> null;
        };
    }
}
