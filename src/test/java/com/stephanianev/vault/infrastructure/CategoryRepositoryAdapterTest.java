package com.stephanianev.vault.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.stephanianev.vault.domain.model.Category;

/**
 * Checks that the seeded categories load with their maximum password ages (CF1).
 *
 * <p>Starting this test also proves the set-up: Flyway creates the schema in an in-memory
 * H2 database, and Hibernate accepts the entities against it ({@code ddl-auto=validate}).
 *
 * <p>{@code @DataJpaTest} would normally run each test in a transaction that keeps the
 * database session open. The console app has no open session between calls, so the test
 * runs without one ({@code NOT_SUPPORTED}) to behave the same way.
 */
@DataJpaTest(showSql = false)
@Import(CategoryRepositoryAdapter.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CategoryRepositoryAdapterTest {

    private static final Category GENERAL = new Category(Category.GENERAL_ID, "General", 365);
    private static final Category WORK = new Category(2, "Work", 180);
    private static final Category FINANCE = new Category(3, "Finance", 90);

    @Autowired
    private CategoryRepositoryAdapter repository;

    @Test
    void findAllReturnsTheThreeSeededCategoriesWithTheirMaximumAges() {
        List<Category> categories = repository.findAll();

        // Compared as a set, because findAll promises no order.
        assertEquals(3, categories.size());
        assertEquals(Set.of(GENERAL, WORK, FINANCE), Set.copyOf(categories));
    }

    @Test
    void findByIdReturnsTheGeneralCategory() {
        assertEquals(GENERAL, repository.findById(Category.GENERAL_ID).orElseThrow());
    }
}
