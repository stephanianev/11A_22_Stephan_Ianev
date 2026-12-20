package com.stephanianev.vault.infrastructure;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * One row of the {@code entry} table. Every text the user typed is held only as
 * AES-GCM ciphertext ({@code ...Enc} fields); {@link EntryMapper} encrypts and decrypts.
 *
 * <p>It implements {@link Persistable} because the id is a UUID chosen by the app, not by
 * the database. Spring Data normally decides "new or existing?" by checking whether the id
 * is still empty. Here it never is, so without {@link #isNew()} Spring Data would treat
 * every new entry as an existing one and run an extra {@code SELECT} before each insert.
 */
@Entity
@Table(name = "entry")
public class EntryEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private CategoryEntity category;

    @Column(name = "title_enc", nullable = false)
    private byte[] titleEnc;

    @Column(name = "url_enc", nullable = false)
    private byte[] urlEnc;

    @Column(name = "username_enc", nullable = false)
    private byte[] usernameEnc;

    @Column(name = "password_enc", nullable = false)
    private byte[] passwordEnc;

    @Column(name = "notes_enc", nullable = false)
    private byte[] notesEnc;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "password_changed_at", nullable = false)
    private Instant passwordChangedAt;

    /** Not a column: true until the row has been inserted or loaded. */
    @Transient
    private boolean isNew;

    /** For JPA only, which creates the object first and then fills in the fields. */
    protected EntryEntity() {
    }

    /**
     * Creates a row that is not stored yet. The other fields are filled in by
     * {@link EntryMapper} before it is saved.
     *
     * @param id the id of the entry
     */
    public EntryEntity(UUID id) {
        this.id = id;
        this.isNew = true;
    }

    /** JPA calls this after inserting or loading the row, so it is no longer new. */
    @PostPersist
    @PostLoad
    void markNotNew() {
        isNew = false;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public CategoryEntity getCategory() {
        return category;
    }

    public void setCategory(CategoryEntity category) {
        this.category = category;
    }

    public byte[] getTitleEnc() {
        return titleEnc;
    }

    public void setTitleEnc(byte[] titleEnc) {
        this.titleEnc = titleEnc;
    }

    public byte[] getUrlEnc() {
        return urlEnc;
    }

    public void setUrlEnc(byte[] urlEnc) {
        this.urlEnc = urlEnc;
    }

    public byte[] getUsernameEnc() {
        return usernameEnc;
    }

    public void setUsernameEnc(byte[] usernameEnc) {
        this.usernameEnc = usernameEnc;
    }

    public byte[] getPasswordEnc() {
        return passwordEnc;
    }

    public void setPasswordEnc(byte[] passwordEnc) {
        this.passwordEnc = passwordEnc;
    }

    public byte[] getNotesEnc() {
        return notesEnc;
    }

    public void setNotesEnc(byte[] notesEnc) {
        this.notesEnc = notesEnc;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Instant getPasswordChangedAt() {
        return passwordChangedAt;
    }

    public void setPasswordChangedAt(Instant passwordChangedAt) {
        this.passwordChangedAt = passwordChangedAt;
    }
}
