package com.stephanianev.vault.infrastructure;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Runs every test of {@link EntryRepositoryAdapterTest} again, on a real PostgreSQL server
 * instead of H2.
 *
 * <p>Starting it already proves that the PostgreSQL migrations run on an empty database and
 * that Hibernate accepts the tables ({@code ddl-auto=validate}). The inherited tests then
 * prove that entries come back unchanged and are stored only as ciphertext.
 *
 * <p>The server runs in a Docker container that is started for this class and removed after
 * it. Without Docker the class is skipped, so the build also passes on a computer that does
 * not have it.
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgresEntryRepositoryAdapterTest extends EntryRepositoryAdapterTest {

    // Not the newest: PostgreSQL 19 exists, but Flyway 12.11, the version Spring Boot 4.2
    // manages, is checked only up to 18. Upgrade once Spring Boot manages a Flyway version
    // that supports 19.
    private static final String POSTGRES_IMAGE = "postgres:18";

    // @ServiceConnection gives the container's address, user and password to Spring.
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(POSTGRES_IMAGE);
}
