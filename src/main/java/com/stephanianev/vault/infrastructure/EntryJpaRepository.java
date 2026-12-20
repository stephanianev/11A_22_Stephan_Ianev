package com.stephanianev.vault.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes {@link EntryEntity} rows. Spring Data writes the implementation.
 *
 * <p>Both read methods load each entry's category in the same query
 * ({@code @EntityGraph}). This is needed, not just faster: the console app has no database
 * session open between calls, so reading a category that was not loaded would throw
 * {@code LazyInitializationException}. It also avoids one extra query per entry.
 */
public interface EntryJpaRepository extends JpaRepository<EntryEntity, UUID> {

    @Override
    @EntityGraph(attributePaths = "category")
    List<EntryEntity> findAll();

    @Override
    @EntityGraph(attributePaths = "category")
    Optional<EntryEntity> findById(UUID id);
}
