package com.stephanianev.vault.infrastructure;

import org.springframework.data.domain.Persistable;

import com.stephanianev.vault.domain.model.VaultMeta;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The single row of the {@code vault_meta} table: the key-derivation settings and the
 * wrapped data key.
 *
 * <p>It implements {@link Persistable} and is always "new". The id is always 1, so
 * without this Spring Data would treat the row as an existing one and update it in place,
 * which would overwrite the only copy of the data key. Always new means saving is always
 * an {@code INSERT}, and a second insert fails on the primary key. Changing the master
 * password (E3, not built) would need its own method that updates the row on purpose.
 */
@Entity
@Table(name = "vault_meta")
public class VaultMetaEntity implements Persistable<Integer> {

    /** The only allowed id; the database enforces it with {@code CHECK (id = 1)}. */
    public static final int ID = 1;

    @Id
    private Integer id;

    @Column(name = "kdf_algorithm", nullable = false)
    private String kdfAlgorithm;

    @Column(name = "kdf_iterations", nullable = false)
    private int kdfIterations;

    @Column(name = "kdf_salt", nullable = false)
    private byte[] kdfSalt;

    @Column(name = "wrapped_dek", nullable = false)
    private byte[] wrappedDek;

    @Column(name = "schema_version", nullable = false)
    private int schemaVersion;

    /** For JPA only, which creates the object first and then fills in the fields. */
    protected VaultMetaEntity() {
    }

    /**
     * @param meta the settings of a newly created vault
     */
    public VaultMetaEntity(VaultMeta meta) {
        this.id = ID;
        this.kdfAlgorithm = meta.kdfAlgorithm();
        this.kdfIterations = meta.kdfIterations();
        this.kdfSalt = meta.kdfSalt();
        this.wrappedDek = meta.wrappedDek();
        this.schemaVersion = meta.schemaVersion();
    }

    /**
     * @return this row as domain settings
     */
    public VaultMeta toVaultMeta() {
        return new VaultMeta(kdfAlgorithm, kdfIterations, kdfSalt, wrappedDek, schemaVersion);
    }

    @Override
    public Integer getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return true;
    }
}
