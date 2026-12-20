package com.stephanianev.vault.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and writes the {@link VaultMetaEntity} row. Spring Data writes the implementation.
 */
public interface VaultMetaJpaRepository extends JpaRepository<VaultMetaEntity, Integer> {
}
