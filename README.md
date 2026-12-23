# Password Vault with Health Auditor

A single-user console app that keeps your passwords in an **encrypted local vault** and tells you **how healthy they are**.

The built-in health auditor checks every stored password for weakness, reuse, age and obvious patterns. It turns the result into a **score from 0 to 100** and keeps a history, so you can watch the score go up as you fix things.

> **Status:** in development. The code is being built over four weeks. The steps under [Build and run](#build-and-run) describe how the finished app will work.

## Features

| Feature | What it does |
| --- | --- |
| Encrypted vault | One master password protects everything. Every field you type into an entry is encrypted with AES-256-GCM and checked for tampering. |
| Entries and categories | Add, view, edit, delete and search entries. Each entry belongs to a category (General, Work, Finance, or your own), and each category sets how old a password may get. |
| Health audit | Four checks (weak, reused, old, username inside the password) produce a 0 to 100 score and a list of what to fix. |
| Audit history | Each audit saves only its score and a count per check, so you see the trend without the file revealing which entries are weak. |
| Password generator | Random passwords of 12 or more characters that are never weaker than the audit allows. |
| Auto-lock | *Planned, not built yet.* The vault will lock itself after 5 minutes without a command (setting `vault.idle-lock-minutes`). Until then, lock it from the main menu before you leave it. |
| Safe input | Passwords are typed hidden and shown as `********` until you choose to reveal one. |

### How the audit scores your vault

| Check | Flags a password that… | Severity |
| --- | --- | --- |
| Weak password | is on a list of common passwords, is shorter than 12 characters, has fewer than 6 different characters, is only digits, or is 12 to 15 characters with fewer than 3 kinds of characters | High (−35) |
| Reused password | is used on more than one entry | High (−35) |
| Old password | is older than its category allows | Medium (−15) |
| Username in password | contains the entry's username or title | Medium (−15) |

Each entry starts at 100 and loses points for its findings, never going below 0. The vault score is the average over all entries. The report also shows how many entries have at least one High finding, so one serious problem can't hide behind a good average.

For a weak password, the report says exactly why it was judged weak by naming every rule it breaks, for example "shorter than 12 characters, only digits".

## How your data is protected

```mermaid
flowchart TD
    MP["Master password<br/>(never stored)"] -->|"PBKDF2-HMAC-SHA256<br/>~600,000 iterations + salt"| KEK["Key-encryption key<br/>(never stored)"]
    KEK -->|"unwraps (AES-256-GCM)"| DEK["Data key<br/>(stored only encrypted)"]
    DEK -->|"encrypts each field (AES-256-GCM)"| F["Title, URL, username,<br/>password, notes"]
```

- The master password unlocks a random data key, and the data key encrypts every field. Changing the master password (*planned, not built yet*) will re-encrypt only the data key, not every entry.
- Each field gets a fresh random nonce and is tied to its own entry and field, so a ciphertext copied somewhere else fails to decrypt.
- A wrong master password is detected because the data key fails to decrypt, so no password hash is stored anywhere.
- Only standard JDK cryptography is used. Nothing is home-made.

### Limits

The vault protects you against **someone who steals the database file**. It does **not** protect against:

- malware or a keylogger on the computer while the app runs,
- a guessable master password (the app refuses weak ones by the rules above, but something like `passwordpassword1` still gets through). The app does not limit how often a wrong master password may be tried: each try takes a noticeable moment, and a limit could not stop someone who has copied the file and tries passwords on it with their own program,
- someone deleting rows, editing the values that are not encrypted (such as dates and categories), or putting back an older copy of the file.

Also good to know:

- The file still shows category names and maximum ages, timestamps, the key-derivation settings, audit scores and counts. It never shows titles, usernames, passwords or notes.
- The file also shows how long each encrypted field is, so someone with the file can tell which passwords are short and which fields are empty.
- When you leave a screen, the app clears it and asks the terminal to clear its scrollback too, so a revealed password is not left behind. Most terminals do this. A terminal that ignores the request keeps its scrollback, and then the password stays there until you clear it yourself.
- Java cannot reliably wipe text from memory, so clearing keys and passwords from memory is best effort.
- The master password cannot be changed yet; that feature is planned. Until then, the only way to get a new one is to create a new vault and type the entries in again.
- Once changing the master password is built, it will not replace the data key. Someone who has an older copy of the file and the old password will still be able to read newer copies.
- **Back up your vault by copying the database file, with the app closed.** Copying it while the app runs can give a broken backup. A forgotten master password cannot be recovered.

## Architecture

A **layered monolith**: one Java application, one process, one embedded database, and four layers with one dependency rule.

```mermaid
flowchart TD
    UI["<b>ui</b><br/>console menus and input"] -->|calls| S["<b>service</b><br/>VaultService, EntryService, CategoryService, AuditService<br/>KeySession holds the unlocked key"]
    S -->|uses| D["<b>domain</b><br/>entries, audit checks, scoring, generator<br/>crypto and repository interfaces<br/>no Spring or JPA"]
    I["<b>infrastructure</b><br/>JPA entities and repositories<br/>AES-GCM and PBKDF2"] -->|implements| D
    I -->|reads and writes| DB[("H2 file<br/>secrets stored as ciphertext")]
```

- `ui` only calls services and contains no business rules or SQL.
- `domain` imports no framework, so it can be tested on its own.
- `infrastructure` implements the interfaces the domain declares, so storage or crypto can be swapped without touching the rest.

### Design patterns

| Pattern | Problem it solves | Where |
| --- | --- | --- |
| **Strategy** | Audit rules differ and more will come; an if/else chain would change for every new rule. Each check is one class behind one interface. | `PasswordCheck` and its four implementations, run by `AuditService` |
| **Repository** | Services must not know SQL, JPA or the ciphertext format, and tests need storage without a database. | Interfaces in `domain.repository`, adapters in `infrastructure` |
| **Builder** | A password policy has many optional settings and must never exist half-built or too weak. `build()` validates once and returns an immutable object. | `PasswordPolicy.builder(rules)` |

## Tech stack

| | |
| --- | --- |
| Language | Java 25 |
| Build | Maven, with the Maven Wrapper (`./mvnw`) |
| Framework | Spring Boot (console only, no web server) and Spring Data JPA with Hibernate |
| Database | H2 in file mode, with Flyway migrations |
| Crypto | JDK `javax.crypto`: AES-256-GCM, PBKDF2-HMAC-SHA256, `SecureRandom` |
| Tests | JUnit 6, Mockito, in-memory H2 |
| CI | GitHub Actions running `./mvnw verify` |

## Build and run

You need **JDK 25**. Maven is not needed, because the wrapper downloads it.

```bash
# Build and run all tests
./mvnw verify

# Start the app
java -jar target/password-vault.jar
```

> **Run it in a real terminal**, not in your IDE's run window. Hidden password input needs a real console, which most IDEs don't provide.

The vault file is created at `~/.password-vault/vault.mv.db`. You can change the location with the `vault.db-path` setting. Give it without the `.mv.db` ending, which the database adds itself, and as a full path or one starting with `./` or `~/`. The database refuses a bare name such as `my-vault`, and the app then stops at start-up:

```bash
# Uses (or creates) /path/to/my-vault.mv.db
java -jar target/password-vault.jar --vault.db-path=/path/to/my-vault
```

The app is used through numbered menus. Press **Ctrl+D** at any prompt to lock the vault and quit.

When you add or edit an entry, type **g** at "Generate a new password?" to let the app make one. Pressing Enter at each question gives 20 characters from all four kinds (lowercase, uppercase, digits, symbols). The new password is saved without being shown; use "reveal" in the entry's details to see it. When editing, the app first asks you to type **y** to confirm, because the saved password is replaced for good; reveal it first if the website still needs it to change your password.

## Project structure

```text
src/main/java/com/stephanianev/vault
├── domain           model, audit checks and scoring, generator,
│                    crypto and repository interfaces (plain Java)
├── service          use cases and the key session
├── infrastructure   JPA, repository adapters, AES-GCM, PBKDF2
├── ui               console menus and input
└── config           start-up wiring of the domain objects
```

## Author

Stephan Ianev
