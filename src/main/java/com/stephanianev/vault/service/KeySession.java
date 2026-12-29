package com.stephanianev.vault.service;

import java.util.Arrays;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import com.stephanianev.vault.domain.exception.VaultLockedException;

/**
 * Holds the unlocked data key while the vault is open. No other class keeps the key.
 *
 * <p>The key is kept as a {@code byte[]}, because a {@link SecretKey} from the JDK cannot be
 * wiped, while an array can be overwritten. Key objects are built only when asked for.
 *
 * <p>Every method is {@code synchronized}. The app has only one thread today, but if an
 * auto-lock timer (E2, not built) were ever added, it could lock the vault from its own thread
 * without another thread reading a half-wiped key.
 */
@Component
public class KeySession {

    private static final String KEY_ALGORITHM = "AES";

    /** The unlocked data key, or {@code null} while the vault is locked. */
    private byte[] dataKey;

    /**
     * Opens the session.
     *
     * @param unlockedDataKey the decrypted data key; it is copied, so the caller should wipe
     *                        its own array afterwards
     */
    public synchronized void unlock(byte[] unlockedDataKey) {
        lock();
        dataKey = unlockedDataKey.clone();
    }

    /** Wipes the data key. Does nothing if the vault is already locked. */
    public synchronized void lock() {
        if (dataKey != null) {
            Arrays.fill(dataKey, (byte) 0);
            dataKey = null;
        }
    }

    public synchronized boolean isUnlocked() {
        return dataKey != null;
    }

    /**
     * Returns the key for one operation. Callers must not store it, or it would stay usable
     * after the vault is locked.
     *
     * @return the data key
     * @throws VaultLockedException if the vault is locked
     */
    public synchronized SecretKey getKey() {
        if (dataKey == null) {
            throw new VaultLockedException();
        }
        return new SecretKeySpec(dataKey, KEY_ALGORITHM);
    }
}
