package com.stephanianev.vault.ui;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.service.CategoryService;
import com.stephanianev.vault.service.PasswordGeneratorService;

/**
 * Asks for the fields of an entry, both when adding and when editing.
 *
 * <p>Every prompt shows the current value in brackets, and pressing Enter keeps it. So an
 * edit changes only what the user types, and nothing is lost by accident. Typing {@code -}
 * clears an optional field. The input rules themselves live in {@link EntryDetails}.
 *
 * <p>Esc, then Enter, leaves the form at any question, except on Windows; see
 * {@link FormConsole}.
 *
 * <p>Before the password, the user can choose to have one generated instead of typing it.
 * When editing, a generated password would replace the saved one for good, so the form asks
 * for confirmation first.
 */
class EntryForm {

    /** Typed into an optional field to empty it, because an empty answer keeps the value. */
    private static final String CLEAR = "-";

    /** Typed before the password prompt to have a password generated. */
    private static final String GENERATE = "g";

    /** Typed to confirm that a generated password replaces the saved one. */
    private static final String CONFIRM_REPLACE = "y";

    private static final String HINT = "Press Enter to keep the value in brackets. Type "
            + CLEAR + " to clear an optional field.";

    private static final String LEAVE_HINT = "Press Esc, then Enter, to leave without saving.";

    /** The values typed so far. Unlike {@link EntryDetails}, it may break the input rules. */
    private record Draft(String title, String url, String username, String password,
            Category category, String notes) {

        static Draft of(EntryDetails details) {
            return new Draft(details.title(), details.url(), details.username(),
                    details.password(), details.category(), details.notes());
        }

        /** @throws IllegalArgumentException if a value breaks an input rule */
        EntryDetails toDetails() {
            return new EntryDetails(title, url, username, password, notes, category);
        }
    }

    private final MenuConsole console;
    private final CategoryService categoryService;
    private final PasswordGeneratorForm generatorForm;

    EntryForm(MenuConsole console, CategoryService categoryService,
            PasswordGeneratorService generatorService) {
        this.console = new FormConsole(console);
        this.categoryService = categoryService;
        // The generator's questions are part of the form, so Esc has to work there too.
        this.generatorForm = new PasswordGeneratorForm(this.console, generatorService);
    }

    /**
     * Asks for the details of a new entry. The category starts as General.
     *
     * @return details that follow the input rules
     * @throws InputEndedException    if the input ends first
     * @throws FormCancelledException if the user leaves the form with Esc
     */
    EntryDetails askForNew() {
        Draft empty = new Draft("", "", "", "", findGeneralCategory(), "");
        // A new entry has no saved password that could be lost.
        return askUntilValid(empty, "");
    }

    /**
     * Asks for changes to an existing entry, starting from its current details.
     *
     * @param current the details before the edit
     * @return details that follow the input rules
     * @throws InputEndedException    if the input ends first
     * @throws FormCancelledException if the user leaves the form with Esc
     */
    EntryDetails askForChanges(EntryDetails current) {
        return askUntilValid(Draft.of(current), current.password());
    }

    /**
     * Asks for every field until {@link EntryDetails} accepts them. After a rejection the
     * form starts again with the values typed so far, so only the wrong one needs retyping.
     *
     * @param savedPassword the password stored in the vault, or empty when adding
     */
    private EntryDetails askUntilValid(Draft draft, String savedPassword) {
        console.println(HINT);
        // Where Esc does not work, following the hint at the last question would save the form.
        if (FormConsole.escReachesTheApp()) {
            console.println(LEAVE_HINT);
        }
        while (true) {
            draft = askEveryField(draft, savedPassword);
            try {
                return draft.toDetails();
            } catch (IllegalArgumentException brokenRule) {
                // The message names the field but never shows its value.
                console.println(brokenRule.getMessage() + ". Please correct it.");
            }
        }
    }

    private Draft askEveryField(Draft draft, String savedPassword) {
        String title = askText("Title", draft.title(), false);
        String url = askText("URL", draft.url(), true);
        String username = askText("Username", draft.username(), true);
        String password = askPassword(draft.password(), savedPassword);
        Category category = askCategory(draft.category());
        String notes = askText("Notes", draft.notes(), true);
        return new Draft(title, url, username, password, category, notes);
    }

    /**
     * @param optional whether {@code -} empties the field; in a required field it is kept
     *                 as typed, because emptying a required field is never allowed anyway
     */
    private String askText(String label, String current, boolean optional) {
        String prompt = current.isEmpty() ? label + ": " : label + " [" + current + "]: ";
        String answer = console.readLine(prompt);
        if (answer.isEmpty()) {
            return current;
        }
        if (optional && answer.equals(CLEAR)) {
            return "";
        }
        return answer;
    }

    /**
     * Generates a password or reads one hidden. The current password is never shown, not
     * even in the prompt. If the user declines to replace the saved password, the hidden
     * prompt follows, where Enter keeps it and typing still gives a new one.
     */
    private String askPassword(String current, String savedPassword) {
        if (askWhetherToGenerate() && mayReplace(current, savedPassword)) {
            return generatorForm.generate();
        }
        String prompt = current.isEmpty()
                ? "Password (hidden): "
                : "Password (hidden, Enter keeps the current one): ";
        char[] typed = console.readPassword(prompt);
        try {
            if (typed.length == 0) {
                return current;
            }
            // EntryDetails needs a String, which cannot be wiped. The typed characters are
            // wiped below anyway, so at least this copy does not stay in memory.
            return new String(typed);
        } finally {
            Arrays.fill(typed, '\0');
        }
    }

    /**
     * Accepts only "g" or Enter. This prompt shows what is typed, so a user who types a
     * password here by mistake is told so at once, instead of having it taken silently as
     * "no". The screen is cleared when the entry is done, so it does not stay there.
     */
    private boolean askWhetherToGenerate() {
        String prompt = "Generate a new password? Type " + GENERATE
                + ", or press Enter to type one yourself: ";
        while (true) {
            String answer = console.readLine(prompt).strip();
            if (answer.isEmpty()) {
                return false;
            }
            if (answer.equalsIgnoreCase(GENERATE)) {
                return true;
            }
            console.println("Please type " + GENERATE + " or just press Enter. "
                    + "The password itself is asked next, hidden.");
        }
    }

    /**
     * Asks before a generated password replaces the one saved in the vault. Most websites ask
     * for the current password before it can be changed, and the vault keeps no copy of the
     * old one, so replacing it by mistake can lock the user out of the account.
     *
     * <p>It asks only while the saved password is still in the form: never when adding, and
     * not after a rejected form if the first pass already replaced it. Only an explicit "y"
     * replaces, so a stray Enter never loses anything.
     *
     * @return true if the password in the form may be replaced
     */
    private boolean mayReplace(String current, String savedPassword) {
        boolean savedPasswordWouldBeLost = !savedPassword.isEmpty()
                && current.equals(savedPassword);
        if (!savedPasswordWouldBeLost) {
            return true;
        }
        String answer = console.readLine("This replaces the saved password, and it cannot be "
                + "recovered. Reveal it first if the website still needs it. Type "
                + CONFIRM_REPLACE + " to replace it, or press Enter to keep it: ");
        return answer.strip().equalsIgnoreCase(CONFIRM_REPLACE);
    }

    private Category askCategory(Category current) {
        List<Category> categories = categoryService.findAll();
        for (int i = 0; i < categories.size(); i++) {
            console.println("  " + (i + 1) + "  " + categories.get(i).name());
        }
        String prompt = "Category [" + current.name() + "]: ";
        Optional<Integer> number = console.readNumber(prompt, categories.size());
        if (number.isEmpty()) {
            return current;
        }
        return categories.get(number.get() - 1);
    }

    private Category findGeneralCategory() {
        for (Category category : categoryService.findAll()) {
            if (category.id() == Category.GENERAL_ID) {
                return category;
            }
        }
        // The migration V2 creates General, so this only happens with a broken database.
        throw new IllegalStateException("The General category is missing");
    }
}
