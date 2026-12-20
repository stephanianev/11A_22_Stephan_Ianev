package com.stephanianev.vault.infrastructure;

import com.stephanianev.vault.domain.model.Category;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One row of the {@code category} table. Nothing in it is encrypted.
 */
@Entity
@Table(name = "category")
public class CategoryEntity {

    @Id
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "max_password_age_days", nullable = false)
    private int maxPasswordAgeDays;

    /** For JPA only, which creates the object first and then fills in the fields. */
    protected CategoryEntity() {
    }

    /**
     * @return this row as a domain category
     */
    public Category toCategory() {
        return new Category(id, name, maxPasswordAgeDays);
    }
}
