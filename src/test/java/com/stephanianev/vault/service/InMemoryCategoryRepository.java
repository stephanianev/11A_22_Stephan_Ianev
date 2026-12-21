package com.stephanianev.vault.service;

import java.util.List;
import java.util.Optional;

import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.repository.CategoryRepository;

/**
 * Stands in for the database in tests. Holds the three categories the migration V2 creates.
 */
public class InMemoryCategoryRepository implements CategoryRepository {

    public static final Category GENERAL = new Category(Category.GENERAL_ID, "General", 365);
    public static final Category WORK = new Category(2, "Work", 180);
    public static final Category FINANCE = new Category(3, "Finance", 90);

    @Override
    public List<Category> findAll() {
        return List.of(GENERAL, WORK, FINANCE);
    }

    @Override
    public Optional<Category> findById(long id) {
        for (Category category : findAll()) {
            if (category.id() == id) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }
}
