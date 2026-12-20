package com.stephanianev.vault.infrastructure;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.stephanianev.vault.domain.model.VaultMeta;
import com.stephanianev.vault.domain.repository.VaultMetaRepository;

/**
 * Implements {@link VaultMetaRepository} with Spring Data JPA.
 *
 * <p>Marked {@code @Component} and not {@code @Repository} on purpose. {@code @Repository}
 * turns on Spring's exception translation, which would replace the {@code IllegalStateException}
 * that {@link VaultMetaRepository#save} promises with Spring's
 * {@code InvalidDataAccessApiUsageException}, so callers could not catch it. The Spring Data
 * repositories still translate their own database errors.
 */
@Component
public class VaultMetaRepositoryAdapter implements VaultMetaRepository {

    private final VaultMetaJpaRepository jpaRepository;

    public VaultMetaRepositoryAdapter(VaultMetaJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<VaultMeta> find() {
        return jpaRepository.findById(VaultMetaEntity.ID).map(VaultMetaEntity::toVaultMeta);
    }

    /**
     * {@inheritDoc}
     *
     * <p>The check gives a clear error. If it were ever bypassed, the insert would still
     * fail on the table's primary key, because the row can only have id 1.
     */
    @Override
    @Transactional
    public void save(VaultMeta meta) {
        if (jpaRepository.existsById(VaultMetaEntity.ID)) {
            throw new IllegalStateException("A vault already exists");
        }
        jpaRepository.save(new VaultMetaEntity(meta));
    }
}
