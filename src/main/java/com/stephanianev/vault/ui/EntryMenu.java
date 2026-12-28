package com.stephanianev.vault.ui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.stephanianev.vault.domain.exception.TamperedDataException;
import com.stephanianev.vault.domain.model.EntryDetails;
import com.stephanianev.vault.domain.model.VaultEntry;
import com.stephanianev.vault.service.CategoryService;
import com.stephanianev.vault.service.EntryService;
import com.stephanianev.vault.service.PasswordGeneratorService;

/**
 * Lets the user view, add, edit and delete entries.
 *
 * <p>Passwords are shown as ******** everywhere. Only "reveal" in the detail view prints a
 * password. Hiding it again or going back clears the screen, and every view starts hidden.
 *
 * <p>The menu and each action get a cleared screen of their own, and the list of entries is
 * cleared too once an entry has been chosen from it. An action that has shown
 * something waits for Enter before the menu comes back, so the result can be read and is
 * then wiped. Where the user has just pressed Enter to cancel or go back, it does not wait
 * a second time.
 */
class EntryMenu {

    private static final String VIEW = "1";
    private static final String ADD = "2";
    private static final String EDIT = "3";
    private static final String DELETE = "4";
    private static final String BACK = "0";
    private static final Set<String> CHOICES = Set.of(VIEW, ADD, EDIT, DELETE, BACK);

    private static final String MASK = "********";

    /** Puts every further line of the notes below the first one, next to the labels. */
    private static final String NEXT_NOTES_LINE = "\n" + " ".repeat("Notes:            ".length());

    /** Typed in the detail view to reveal the password, and typed again to hide it. */
    private static final String REVEAL_OR_HIDE = "r";
    private static final String CONFIRM_DELETE = "y";

    /** Shows dates in the computer's own time zone, to the minute. */
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final MenuConsole console;
    private final EntryService entryService;
    private final EntryForm form;

    EntryMenu(MenuConsole console, EntryService entryService, CategoryService categoryService,
            PasswordGeneratorService generatorService) {
        this.console = console;
        this.entryService = entryService;
        this.form = new EntryForm(console, categoryService, generatorService);
    }

    /**
     * Shows the entry menu until the user goes back, or until an entry turns out to be
     * damaged. Then it says so and returns to the main menu.
     *
     * @throws InputEndedException if the input ends
     */
    void run() {
        boolean backChosen = false;
        while (!backChosen) {
            try {
                backChosen = runOnce();
            } catch (FormCancelledException e) {
                // The form was left before anything was saved. The loop shows the menu again.
                backChosen = false;
            } catch (TamperedDataException e) {
                console.println(MenuConsole.DAMAGED_VAULT_FILE);
                console.waitForEnter();
                return;
            }
        }
    }

    /** @return true if the user chose to go back */
    private boolean runOnce() {
        console.clearScreen();
        console.println("Entries");
        console.println("  " + VIEW + "  View entries");
        console.println("  " + ADD + "  Add an entry");
        console.println("  " + EDIT + "  Edit an entry");
        console.println("  " + DELETE + "  Delete an entry");
        console.println("  " + BACK + "  Back");
        String choice = console.readChoice(CHOICES);
        if (choice.equals(BACK)) {
            return true;
        }

        console.clearScreen();
        switch (choice) {
            case VIEW -> chooseEntry().ifPresent(this::showDetails);
            case ADD -> add();
            case EDIT -> chooseEntry().ifPresent(this::edit);
            case DELETE -> chooseEntry().ifPresent(this::delete);
        }
        return false;
    }

    /**
     * Shows the numbered list and asks which entry to use.
     *
     * @return the chosen entry, or empty if there are none or the user pressed Enter
     */
    private Optional<VaultEntry> chooseEntry() {
        List<VaultEntry> entries = entryService.findAll();
        if (entries.isEmpty()) {
            console.println("There are no entries yet.");
            console.waitForEnter();
            return Optional.empty();
        }
        printNumbered(entries);
        Optional<Integer> number =
                console.readNumber("Entry number (Enter to go back): ", entries.size());
        if (number.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(entries.get(number.get() - 1));
    }

    private void printNumbered(List<VaultEntry> entries) {
        for (int i = 0; i < entries.size(); i++) {
            console.println("  " + (i + 1) + "  " + describe(entries.get(i).details()));
        }
    }

    /** Title, category and username if any, for example "Bank  (Finance, user steph)". */
    private String describe(EntryDetails details) {
        String user = details.username().isEmpty() ? "" : ", user " + details.username();
        return details.title() + "  (" + details.category().name() + user + ")";
    }

    /**
     * Shows one entry, with the password hidden at first. Each "r" clears the screen and draws
     * the entry again with the password revealed or hidden, so a hidden password is really
     * gone from the screen. Any other answer goes back.
     */
    private void showDetails(VaultEntry entry) {
        boolean revealed = false;
        String answer;
        do {
            console.clearScreen();
            printDetails(entry, revealed);
            String action = revealed ? "hide" : "reveal";
            answer = console.readLine("Type " + REVEAL_OR_HIDE + " to " + action
                    + " the password, or press Enter to go back: ");
            revealed = !revealed;
        } while (answer.strip().equalsIgnoreCase(REVEAL_OR_HIDE));
    }

    private void printDetails(VaultEntry entry, boolean revealed) {
        EntryDetails details = entry.details();
        String password = revealed ? details.password() : MASK;
        console.println("Title:            " + details.title());
        console.println("URL:              " + details.url());
        console.println("Username:         " + details.username());
        console.println("Password:         " + password);
        console.println("Category:         " + details.category().name());
        console.println("Notes:            "
                + details.notes().replace("\n", NEXT_NOTES_LINE));
        console.println("Added:            " + format(entry.createdAt()));
        console.println("Last edited:      " + format(entry.updatedAt()));
        console.println("Password changed: " + format(entry.passwordChangedAt()));
    }

    private void add() {
        EntryDetails details = form.askForNew();
        entryService.add(details);
        console.println("The entry has been added.");
        console.waitForEnter();
    }

    private void edit(VaultEntry entry) {
        console.clearScreen();
        EntryDetails changed = form.askForChanges(entry.details());
        entryService.edit(entry.id(), changed);
        console.println("The entry has been saved.");
        console.waitForEnter();
    }

    /**
     * Deletes only after an explicit "y", so a stray Enter never deletes anything. The list is
     * no longer on screen, so the category and username are shown with the title: they tell
     * apart two entries with the same title.
     */
    private void delete(VaultEntry entry) {
        console.clearScreen();
        console.println(describe(entry.details()));
        String answer = console.readLine("Delete this entry? Type "
                + CONFIRM_DELETE + " to delete it, or anything else to keep it: ");
        if (answer.strip().equalsIgnoreCase(CONFIRM_DELETE)) {
            entryService.delete(entry.id());
            console.println("The entry has been deleted.");
        } else {
            console.println("Nothing was deleted.");
        }
        console.waitForEnter();
    }

    private String format(Instant time) {
        return DATE_FORMAT.format(time);
    }
}
