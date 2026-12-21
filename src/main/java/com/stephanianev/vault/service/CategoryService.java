package com.stephanianev.vault.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.repository.CategoryRepository;

/**
 * Reads the categories, so the entry menu can offer them. Categories are stored in plain
 * text, so this service needs no key.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    /**
     * Loads every category, sorted by id, so General ({@link Category#GENERAL_ID}) comes first.
     *
     * @return all categories
     */
    public List<Category> findAll() {
        // A copy, because the repository does not promise a list that can be sorted.
        List<Category> categories = new ArrayList<>(categoryRepository.findAll());
        categories.sort(Comparator.comparingLong(Category::id));
        return categories;
    }
}
