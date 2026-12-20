package com.stephanianev.vault.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes {@link CategoryEntity} rows. Spring Data writes the implementation.
 */
public interface CategoryJpaRepository extends JpaRepository<CategoryEntity, Long> {
}
