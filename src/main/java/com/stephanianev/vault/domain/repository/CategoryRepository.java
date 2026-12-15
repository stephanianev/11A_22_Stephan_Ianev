package com.stephanianev.vault.domain.repository;

import java.util.List;
import java.util.Optional;

import com.stephanianev.vault.domain.model.Category;

/**
 * Reads the categories. No method takes a key, because categories are stored in plain text.
 */
public interface CategoryRepository {

    /**
     * Loads every category.
     *
     * @return all categories; never empty, because a migration adds the first three
     */
    List<Category> findAll();

    /**
     * Loads one category.
     *
     * @param id the id of the category, for example {@link Category#GENERAL_ID}
     * @return the category, or empty if no category has this id
     */
    Optional<Category> findById(long id);
}
