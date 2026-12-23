package com.stephanianev.vault.service;

import org.springframework.stereotype.Service;

import com.stephanianev.vault.domain.audit.PasswordStrengthRules;
import com.stephanianev.vault.domain.generator.PasswordGenerator;
import com.stephanianev.vault.domain.generator.PasswordPolicy;

/**
 * Lets the console generate passwords. The console only calls services, so this service
 * hands out a policy builder that already knows the strength rules, and runs the generator.
 * Generating needs no key, so it works the same whether the vault is locked or not.
 */
@Service
public class PasswordGeneratorService {

    private final PasswordStrengthRules rules;
    private final PasswordGenerator generator;

    public PasswordGeneratorService(PasswordStrengthRules rules, PasswordGenerator generator) {
        this.rules = rules;
        this.generator = generator;
    }

    /**
     * Starts a new policy, with the default length and no character sets yet.
     *
     * @return a builder that checks its settings against the app's strength rules
     */
    public PasswordPolicy.Builder policyBuilder() {
        return PasswordPolicy.builder(rules);
    }

    /**
     * Generates one password.
     *
     * @param policy the length and character sets, from {@link #policyBuilder()}
     * @return a random password that the weak-password check does not flag
     */
    public String generate(PasswordPolicy policy) {
        return generator.generate(policy);
    }
}
