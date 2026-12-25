package com.stephanianev.vault.domain.audit;

import java.util.Set;

/**
 * How hard a password is to guess, as {@link PasswordStrengthEstimator} sees it.
 *
 * @param score  from 0 (guessed at once) to 100 (as good as a random password)
 * @param pieces the kinds of predictable pieces found, in the order of the enum; empty if
 *               there are none
 */
public record PasswordStrength(int score, Set<PredictablePiece> pieces) {
}
