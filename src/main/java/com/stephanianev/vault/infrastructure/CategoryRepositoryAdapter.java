package com.stephanianev.vault.infrastructure;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.repository.CategoryRepository;

/**
 * Implements {@link CategoryRepository} with Spring Data JPA.
 *
 * <p>{@code @Component}, not {@code @Repository}: see {@link VaultMetaRepositoryAdapter}.
 */
@Component
public class CategoryRepositoryAdapter implements CategoryRepository {

    private final CategoryJpaRepository jpaRepository;

    public CategoryRepositoryAdapter(CategoryJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<Category> findAll() {
        List<Category> categories = new ArrayList<>();
        for (CategoryEntity entity : jpaRepository.findAll()) {
            categories.add(entity.toCategory());
        }
        return categories;
    }

    @Override
    public Optional<Category> findById(long id) {
        return jpaRepository.findById(id).map(CategoryEntity::toCategory);
    }
}
