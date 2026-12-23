package com.stephanianev.vault.domain.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.audit.Weakness;
import com.stephanianev.vault.domain.model.EntryDetails;

/**
 * The settings for generating passwords: a length and the character sets to draw from.
 *
 * <p>A policy is made with a {@link Builder} (the Builder pattern), for example:
 * <pre>{@code
 * PasswordPolicy policy = PasswordPolicy.builder(rules)
 *         .length(20).lowercase().uppercase().digits().symbols()
 *         .build();
 * }</pre>
 * There are many optional settings, and a policy must never exist half-built or too weak.
 * {@link Builder#build()} checks the settings once and returns an object that cannot be
 * changed afterwards, which setters could not guarantee.
 */
public final class PasswordPolicy {

    /** Used when the builder is not given a length. */
    public static final int DEFAULT_LENGTH = 20;

    /** The longest password an entry can hold, so a generated one always fits. */
    public static final int MAX_LENGTH = EntryDetails.MAX_FIELD_LENGTH;

    private final int length;
    private final Set<CharacterSet> characterSets;

    private PasswordPolicy(int length, Set<CharacterSet> characterSets) {
        this.length = length;
        // A copy, so that later calls on the builder cannot change this policy.
        this.characterSets = Collections.unmodifiableSet(EnumSet.copyOf(characterSets));
    }

    /**
     * Starts a new policy with the default length and no character sets.
     *
     * @param rules the rules that decide whether the settings would give weak passwords
     * @return a builder; at least one character set must be added before {@code build()}
     */
    public static Builder builder(PasswordStrengthRules rules) {
        return new Builder(rules);
    }

    /** @return how many characters each password has */
    public int length() {
        return length;
    }

    /** @return the chosen character sets, at least one; the set cannot be changed */
    public Set<CharacterSet> characterSets() {
        return characterSets;
    }

    /** Collects the settings of a {@link PasswordPolicy} and checks them in {@link #build}. */
    public static final class Builder {

        private final PasswordStrengthRules rules;
        private int length = DEFAULT_LENGTH;
        private final Set<CharacterSet> characterSets = EnumSet.noneOf(CharacterSet.class);

        private Builder(PasswordStrengthRules rules) {
            this.rules = rules;
        }

        /** Sets the length of each password. It is checked in {@link #build}. */
        public Builder length(int length) {
            this.length = length;
            return this;
        }

        /** Adds the lowercase letters a to z. */
        public Builder lowercase() {
            characterSets.add(CharacterSet.LOWERCASE);
            return this;
        }

        /** Adds the uppercase letters A to Z. */
        public Builder uppercase() {
            characterSets.add(CharacterSet.UPPERCASE);
            return this;
        }

        /** Adds the digits 0 to 9. */
        public Builder digits() {
            characterSets.add(CharacterSet.DIGITS);
            return this;
        }

        /** Adds the symbols of {@link CharacterSet#SYMBOLS}. */
        public Builder symbols() {
            characterSets.add(CharacterSet.SYMBOLS);
            return this;
        }

        /**
         * Checks the settings and makes the policy.
         *
         * @return a policy whose passwords the weak-password check will not flag for their
         *         length or kinds of characters
         * @throws IllegalArgumentException if no character set was chosen, the length is over
         *                                  {@link #MAX_LENGTH}, or the passwords would be weak;
         *                                  the message says which, in words for the user
         */
        public PasswordPolicy build() {
            if (characterSets.isEmpty()) {
                throw new IllegalArgumentException("Choose at least one kind of character");
            }
            if (length > MAX_LENGTH) {
                throw new IllegalArgumentException(
                        "A password can have at most " + MAX_LENGTH + " characters");
            }
            // Every generated password contains each chosen set at least once, so the number
            // of sets is exactly the number of character classes in every password.
            boolean onlyDigits = characterSets.equals(EnumSet.of(CharacterSet.DIGITS));
            List<Weakness> weaknesses =
                    rules.findPolicyWeaknesses(length, characterSets.size(), onlyDigits);
            if (!weaknesses.isEmpty()) {
                throw new IllegalArgumentException(
                        "These settings would give weak passwords: " + describe(weaknesses));
            }
            return new PasswordPolicy(length, characterSets);
        }

        /** For example "shorter than 12 characters, only digits". */
        private String describe(List<Weakness> weaknesses) {
            List<String> descriptions = new ArrayList<>();
            for (Weakness weakness : weaknesses) {
                descriptions.add(weakness.description());
            }
            return String.join(", ", descriptions);
        }
    }
}
