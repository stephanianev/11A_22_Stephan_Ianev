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
 * Lets the user list, view, add, edit and delete entries.
 *
 * <p>Passwords are shown as ******** everywhere. Only "reveal" in the detail view
 * prints a password, once; the next view hides it again.
 *
 * <p>The menu and each action get a cleared screen of their own. An action that has shown
 * something waits for Enter before the menu comes back, so the result can be read and is
 * then wiped. Where the user has just pressed Enter to cancel or go back, it does not wait
 * a second time.
 */
class EntryMenu {

    private static final String LIST = "1";
    private static final String VIEW = "2";
    private static final String ADD = "3";
    private static final String EDIT = "4";
    private static final String DELETE = "5";
    private static final String BACK = "0";
    private static final Set<String> CHOICES = Set.of(LIST, VIEW, ADD, EDIT, DELETE, BACK);

    private static final String MASK = "********";
    private static final String REVEAL = "r";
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
        console.println("  " + LIST + "  List entries");
        console.println("  " + VIEW + "  View an entry");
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
            case LIST -> list();
            case VIEW -> chooseEntry().ifPresent(this::showDetails);
            case ADD -> add();
            case EDIT -> chooseEntry().ifPresent(this::edit);
            case DELETE -> chooseEntry().ifPresent(this::delete);
        }
        return false;
    }

    private void list() {
        List<VaultEntry> entries = entryService.findAll();
        if (entries.isEmpty()) {
            console.println("There are no entries yet.");
        } else {
            printNumbered(entries);
        }
        console.waitForEnter();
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
                console.readNumber("Entry number (Enter to cancel): ", entries.size());
        if (number.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(entries.get(number.get() - 1));
    }

    /** One line per entry: number, title, username if any, and category. No password. */
    private void printNumbered(List<VaultEntry> entries) {
        for (int i = 0; i < entries.size(); i++) {
            EntryDetails details = entries.get(i).details();
            String user = details.username().isEmpty() ? "" : ", user " + details.username();
            console.println("  " + (i + 1) + "  " + details.title()
                    + "  (" + details.category().name() + user + ")");
        }
    }

    private void showDetails(VaultEntry entry) {
        EntryDetails details = entry.details();
        console.println("Title:            " + details.title());
        console.println("URL:              " + details.url());
        console.println("Username:         " + details.username());
        console.println("Password:         " + MASK);
        console.println("Category:         " + details.category().name());
        console.println("Notes:            " + details.notes());
        console.println("Added:            " + format(entry.createdAt()));
        console.println("Last edited:      " + format(entry.updatedAt()));
        console.println("Password changed: " + format(entry.passwordChangedAt()));

        String answer = console.readLine(
                "Type " + REVEAL + " to reveal the password, or press Enter to go back: ");
        // Any other answer means "go back", and the user has just pressed a key for it, so
        // waiting for Enter again would only be in the way.
        if (answer.strip().equalsIgnoreCase(REVEAL)) {
            console.println("Password:         " + details.password());
            console.waitForEnter();
        }
    }

    private void add() {
        EntryDetails details = form.askForNew();
        entryService.add(details);
        console.println("The entry has been added.");
        console.waitForEnter();
    }

    private void edit(VaultEntry entry) {
        EntryDetails changed = form.askForChanges(entry.details());
        entryService.edit(entry.id(), changed);
        console.println("The entry has been saved.");
        console.waitForEnter();
    }

    /** Deletes only after an explicit "y", so a stray Enter never deletes anything. */
    private void delete(VaultEntry entry) {
        String answer = console.readLine("Delete \"" + entry.details().title() + "\"? Type "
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
