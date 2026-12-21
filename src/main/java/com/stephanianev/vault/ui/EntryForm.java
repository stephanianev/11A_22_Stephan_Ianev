package com.stephanianev.vault.ui;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import com.stephanianev.vault.domain.model.Category;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.service.CategoryService;

/**
 * Asks for the fields of an entry, both when adding and when editing.
 *
 * <p>Every prompt shows the current value in brackets, and pressing Enter keeps it. So an
 * edit changes only what the user types, and nothing is lost by accident. Typing {@code -}
 * clears an optional field. The input rules themselves live in {@link EntryDetails}.
 */
class EntryForm {

    /** Typed into an optional field to empty it, because an empty answer keeps the value. */
    private static final String CLEAR = "-";

    private static final String HINT = "Press Enter to keep the value in brackets. Type "
            + CLEAR + " to clear an optional field.";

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

    EntryForm(MenuConsole console, CategoryService categoryService) {
        this.console = console;
        this.categoryService = categoryService;
    }

    /**
     * Asks for the details of a new entry. The category starts as General.
     *
     * @return details that follow the input rules
     * @throws InputEndedException if the input ends first
     */
    EntryDetails askForNew() {
        Draft empty = new Draft("", "", "", "", findGeneralCategory(), "");
        return askUntilValid(empty);
    }

    /**
     * Asks for changes to an existing entry, starting from its current details.
     *
     * @param current the details before the edit
     * @return details that follow the input rules
     * @throws InputEndedException if the input ends first
     */
    EntryDetails askForChanges(EntryDetails current) {
        return askUntilValid(Draft.of(current));
    }

    /**
     * Asks for every field until {@link EntryDetails} accepts them. After a rejection the
     * form starts again with the values typed so far, so only the wrong one needs retyping.
     */
    private EntryDetails askUntilValid(Draft draft) {
        console.println(HINT);
        while (true) {
            draft = askEveryField(draft);
            try {
                return draft.toDetails();
            } catch (IllegalArgumentException brokenRule) {
                // The message names the field but never shows its value.
                console.println(brokenRule.getMessage() + ". Please correct it.");
            }
        }
    }

    private Draft askEveryField(Draft draft) {
        String title = askText("Title", draft.title(), false);
        String url = askText("URL", draft.url(), true);
        String username = askText("Username", draft.username(), true);
        String password = askPassword(draft.password());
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
     * Reads the password hidden. The current password is never shown, not even in the
     * prompt.
     */
    private String askPassword(String current) {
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
