package com.stephanianev.vault.service;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.crypto.CryptoService;
import com.stephanianev.vault.domain.crypto.KeyDerivation;
import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.exception.WrongMasterPasswordException;
import com.stephanianev.vault.domain.model.VaultMeta;
import com.stephanianev.vault.domain.repository.VaultMetaRepository;

/**
 * Creates, unlocks and locks the vault.
 *
 * <p>There are two keys. A random data key encrypts the entries. It is
 * stored only in encrypted ("wrapped") form, and the key that unwraps it is derived from the
 * master password each time. So the master password itself is never stored.
 */
@Service
public class VaultService {

    /** Follows the OWASP advice for PBKDF2-HMAC-SHA256. Each vault stores its own count. */
    private static final int KDF_ITERATIONS = 600_000;

    private static final int SALT_LENGTH_BYTES = 16;
    private static final int DATA_KEY_LENGTH_BYTES = 32;

    /** The version of the encrypted data format, not of the SQL schema. */
    private static final int DATA_FORMAT_VERSION = 1;

    /** Binds the wrapped data key to its place in the database. */
    private static final byte[] DATA_KEY_ASSOCIATED_DATA = "vault_meta:dek".getBytes(UTF_8);

    private final VaultMetaRepository vaultMetaRepository;
    private final KeyDerivation keyDerivation;
    private final CryptoService cryptoService;
    private final PasswordStrengthRules strengthRules;
    private final KeySession keySession;
    private final SecureRandom secureRandom = new SecureRandom();

    public VaultService(VaultMetaRepository vaultMetaRepository, KeyDerivation keyDerivation,
            CryptoService cryptoService, PasswordStrengthRules strengthRules,
            KeySession keySession) {
        this.vaultMetaRepository = vaultMetaRepository;
        this.keyDerivation = keyDerivation;
        this.cryptoService = cryptoService;
        this.strengthRules = strengthRules;
        this.keySession = keySession;
    }

    /**
     * @return true if a vault has been created in this database
     */
    public boolean vaultExists() {
        return vaultMetaRepository.find().isPresent();
    }

    /**
     * Checks a new master password before the user is asked to type it again. {@link #create}
     * runs the same check itself, so this one is only for an earlier message.
     *
     * @param masterPassword the password to check; it is not changed and not wiped, because
     *                       the caller still needs it
     * @return true if the password is too weak for a master password
     */
    public boolean isWeakMasterPassword(char[] masterPassword) {
        return strengthRules.isWeak(masterPassword);
    }

    /**
     * Creates the vault and leaves it unlocked.
     *
     * @param masterPassword the chosen master password; overwritten with zeros before this
     *                       method returns, also when it fails
     * @throws IllegalArgumentException if the master password is weak
     * @throws IllegalStateException    if a vault already exists
     */
    public void create(char[] masterPassword) {
        byte[] dataKey = randomBytes(DATA_KEY_LENGTH_BYTES);
        try {
            if (strengthRules.isWeak(masterPassword)) {
                throw new IllegalArgumentException("The master password is too weak");
            }
            byte[] salt = randomBytes(SALT_LENGTH_BYTES);
            SecretKey wrappingKey = keyDerivation.derive(masterPassword, salt, KDF_ITERATIONS);
            byte[] wrappedDataKey =
                    cryptoService.encrypt(dataKey, wrappingKey, DATA_KEY_ASSOCIATED_DATA);

            vaultMetaRepository.save(new VaultMeta(keyDerivation.algorithm(), KDF_ITERATIONS,
                    salt, wrappedDataKey, DATA_FORMAT_VERSION));
            // Only after saving: if the save fails, entries must not be encrypted with a
            // data key that is stored nowhere, because nobody could ever read them again.
            keySession.unlock(dataKey);
        } finally {
            Arrays.fill(dataKey, (byte) 0);
            Arrays.fill(masterPassword, '\0');
        }
    }

    /**
     * Unlocks the vault.
     *
     * @param masterPassword the typed master password; overwritten with zeros before this
     *                       method returns, also when it fails
     * @throws WrongMasterPasswordException if the master password is wrong
     * @throws IllegalStateException        if there is no vault, or this version of the app
     *                                      cannot read it
     */
    public void unlock(char[] masterPassword) {
        try {
            VaultMeta meta = vaultMetaRepository.find()
                    .orElseThrow(() -> new IllegalStateException("There is no vault to unlock"));
            requireSupportedFormat(meta);

            SecretKey wrappingKey =
                    keyDerivation.derive(masterPassword, meta.kdfSalt(), meta.kdfIterations());
            byte[] dataKey = unwrapDataKey(meta.wrappedDek(), wrappingKey);
            keySession.unlock(dataKey);
            Arrays.fill(dataKey, (byte) 0);
        } finally {
            Arrays.fill(masterPassword, '\0');
        }
    }

    /** Locks the vault. Does nothing if it is already locked. */
    public void lock() {
        keySession.lock();
    }

    public boolean isUnlocked() {
        return keySession.isUnlocked();
    }

    /**
     * Without this check, a vault made by a newer version of the app would fail to unlock
     * with a misleading "wrong master password".
     */
    private void requireSupportedFormat(VaultMeta meta) {
        boolean sameVersion = meta.schemaVersion() == DATA_FORMAT_VERSION;
        boolean sameAlgorithm = meta.kdfAlgorithm().equals(keyDerivation.algorithm());
        if (!sameVersion || !sameAlgorithm) {
            throw new IllegalStateException("This version of the app cannot read this vault");
        }
    }

    /** No password hash is stored: a wrong password shows up as a key that fails to decrypt. */
    private byte[] unwrapDataKey(byte[] wrappedDataKey, SecretKey wrappingKey) {
        try {
            return cryptoService.decrypt(wrappedDataKey, wrappingKey, DATA_KEY_ASSOCIATED_DATA);
        } catch (TamperedDataException e) {
            throw new WrongMasterPasswordException(e);
        }
    }

    private byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        secureRandom.nextBytes(bytes);
        return bytes;
    }
}
