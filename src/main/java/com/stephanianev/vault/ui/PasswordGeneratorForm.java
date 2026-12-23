package com.stephanianev.vault.ui;

import java.util.Optional;

import com.stephanianev.vault.domain.generator.PasswordPolicy;
import com.stephanianev.vault.service.PasswordGeneratorService;

/**
 * Asks for the generator settings and generates a password, for the entry form. Pressing
 * Enter at every question gives the default: 20 characters from all four sets.
 *
 * <p>The new password is never printed. Like any other, it can be seen with "reveal" in the
 * entry's detail view.
 */
class PasswordGeneratorForm {

    private static final String YES = "y";
    private static final String NO = "n";

    private final MenuConsole console;
    private final PasswordGeneratorService generatorService;

    PasswordGeneratorForm(MenuConsole console, PasswordGeneratorService generatorService) {
        this.console = console;
        this.generatorService = generatorService;
    }

    /**
     * Asks for settings until the policy accepts them, then generates a password.
     *
     * @return the new password
     * @throws InputEndedException if the input ends first
     */
    String generate() {
        PasswordPolicy policy = askForPolicy();
        String password = generatorService.generate(policy);
        console.println("A new password has been generated.");
        return password;
    }

    /**
     * After a rejection all settings are asked again, because the problem may lie in the
     * length or in the sets, and only the user knows which one to change.
     */
    private PasswordPolicy askForPolicy() {
        while (true) {
            PasswordPolicy.Builder builder = generatorService.policyBuilder();
            askLength(builder);
            askCharacterSets(builder);
            try {
                return builder.build();
            } catch (IllegalArgumentException rejected) {
                console.println(rejected.getMessage() + ". Please choose other settings.");
            }
        }
    }

    private void askLength(PasswordPolicy.Builder builder) {
        String prompt = "Length [" + PasswordPolicy.DEFAULT_LENGTH + "]: ";
        Optional<Integer> length = console.readNumber(prompt, PasswordPolicy.MAX_LENGTH);
        // Empty means Enter, so the builder keeps its default length.
        length.ifPresent(builder::length);
    }

    private void askCharacterSets(PasswordPolicy.Builder builder) {
        if (askYesOrNo("Lowercase letters")) {
            builder.lowercase();
        }
        if (askYesOrNo("Uppercase letters")) {
            builder.uppercase();
        }
        if (askYesOrNo("Digits")) {
            builder.digits();
        }
        if (askYesOrNo("Symbols")) {
            builder.symbols();
        }
    }

    /** @return true for "y" or just Enter, false for "n"; anything else is asked again */
    private boolean askYesOrNo(String label) {
        String prompt = label + " (" + YES + "/" + NO + ") [" + YES + "]: ";
        while (true) {
            String answer = console.readLine(prompt).strip();
            if (answer.isEmpty() || answer.equalsIgnoreCase(YES)) {
                return true;
            }
            if (answer.equalsIgnoreCase(NO)) {
                return false;
            }
            console.println("Please type " + YES + " or " + NO + ", or just press Enter.");
        }
    }
}
