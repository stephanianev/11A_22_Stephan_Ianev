# Password Vault with Health Auditor

A single-user console app that keeps your passwords in an **encrypted local vault** and tells you **how healthy they are**.

The built-in health auditor checks every stored password for weakness, reuse, age and obvious patterns. It turns the result into a **score from 0 to 100** that goes up as you fix things. A history of past scores is planned.

> **Status:** in development. The app works and can be used as described under [Build and run](#build-and-run). Features marked *planned, not built yet* are still missing.

## Features

| Feature | What it does |
| --- | --- |
| Encrypted vault | One master password protects everything. Every field you type into an entry is encrypted with AES-256-GCM and checked for tampering. |
| Entries and categories | Add, view, edit and delete entries. Each entry belongs to a category (General, Work or Finance), and each category sets how old a password may get. *Planned, not built yet:* searching entries and adding your own categories. |
| Health audit | Five checks (weak, reused, similar, old, username inside the password) produce a 0 to 100 score and a list of what to fix, worst entry first. |
| Audit history | *Planned, not built yet.* Each audit will save only its score and a count per check, so you see the trend without the file revealing which entries are weak. Until then, nothing about an audit is saved. |
| Password generator | Random passwords of 12 or more characters that never break a rule of the weak-password check. |
| Auto-lock | *Planned, not built yet.* The vault will lock itself after 5 minutes without a command (setting `vault.idle-lock-minutes`). Until then, lock it from the main menu before you leave it. |
| Safe input | Passwords are typed hidden and shown as `********` until you choose to reveal one. |

### How the audit scores your vault

| Check | Flags a password that… | Points lost | Severity |
| --- | --- | --- | --- |
| Weak password | breaks a rule or is easy to guess (see below) | 100 − strength, and at least 35 if it breaks a rule | High if it breaks a rule or its strength is under 70, otherwise Medium |
| Reused password | is used on more than one entry | 30 for one other entry, 40 for two, 50 for three or more | High |
| Similar password | differs from another entry's password only in capitals or in what follows its last letter, such as `Falcon#2023` and `falcon#2024!` | 20 | Medium |
| Old password | is older than its category allows | 10, or 20 if it is more than twice as old as allowed | Medium |
| Username in password | contains the entry's username or title | 15 | Medium |

Each entry starts at 100 and loses the points of its findings, never going below 0. The vault score is the average over all entries. The report lists the entries from the lowest score up and shows what each finding costs. It also shows how many entries have at least one High finding, so one serious problem can't hide behind a good average.

**The rules.** A password breaks a rule if it is on a list of common passwords, is shorter than 12 characters, has fewer than 6 different characters, is only digits, or is 12 to 15 characters with fewer than 3 kinds of characters.

**The strength** is an estimate of how many guesses the password would take, counted in bits: each extra bit doubles the guesses. The audit reads the password from left to right, looks for predictable pieces and adds up their bits. 70 bits or more is a strength of 100.

| Piece | Example | Bits |
| --- | --- | --- |
| Common word, also with swapped characters (a=@, o=0, i=1, e=3, s=$ or 5) | `dragon`, `P@ssw0rd` | 10, or 11 with capitals or swaps |
| Repeated character or sequence, 3 or longer | `aaaa`, `abcd`, `4321` | one ordinary character + log2(length) |
| Neighbouring keys, 4 or longer | `qwerty` | one ordinary character + log2(length) |
| Year from 1900 to 2099 | `2024` | 7 |
| A part of 4 or more characters that already appeared, also with other capitals or swapped characters | the second half of `Kolibri7Kolibri7` | 1 |
| Any other character | `k` | log2(number of characters to choose from), for example 4.7 with only lowercase letters and 6.6 with all four kinds |

For example, `P@ssw0rd2024` breaks no rule, but it is only a common word (11 bits) and a year (7 bits). Its 18 bits give a strength of 26, so it costs 74 points.

For a weak password, the report names every broken rule and every kind of predictable piece, for example "shorter than 12 characters, contains a year". It never shows the piece itself.

The strength is only an estimate. A word that is not on the bundled list of 1,000 counts as random letters, so a passphrase such as `correct horse battery staple` is rated higher than it deserves. A generated password of only 12 to 16 characters can also contain a predictable piece by chance and lose points for it.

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
- a guessable master password (the app refuses one that breaks a rule of the weak-password check, but it does not use the strength estimate, so something like `passwordpassword1` still gets through). The app does not limit how often a wrong master password may be tried: each try takes a noticeable moment, and a limit could not stop someone who has copied the file and tries passwords on it with their own program,
- someone deleting rows, editing the values that are not encrypted (such as dates and categories), or putting back an older copy of the file.

Also good to know:

- The file still shows category names and maximum ages, timestamps and the key-derivation settings, and once the audit history is built also audit scores and counts. It never shows titles, usernames, passwords or notes.
- The file also shows how long each encrypted field is, so someone with the file can tell which passwords are short and which fields are empty.
- When you leave a screen, the app clears it and asks the terminal to clear its scrollback too, so a revealed password is not left behind. Most terminals do this. A terminal that ignores the request keeps its scrollback, and then the password stays there until you clear it yourself.
- Java cannot reliably wipe text from memory, so clearing keys and passwords from memory is best effort.
- The master password cannot be changed yet; that feature is planned. Until then, the only way to get a new one is to create a new vault and type the entries in again.
- Once changing the master password is built, it will not replace the data key. Someone who has an older copy of the file and the old password will still be able to read newer copies.
- **Back up your vault by copying the database file, with the app closed.** Copying it while the app runs can give a broken backup. A forgotten master password cannot be recovered.

## Architecture

A **layered monolith**: one Java application, one process, one database (embedded by default), and four layers with one dependency rule.

```mermaid
flowchart TD
    UI["<b>ui</b><br/>console menus and input"] -->|calls| S["<b>service</b><br/>VaultService, EntryService, CategoryService, AuditService<br/>KeySession holds the unlocked key"]
    S -->|uses| D["<b>domain</b><br/>entries, audit checks, scoring, generator<br/>crypto and repository interfaces<br/>no Spring or JPA"]
    I["<b>infrastructure</b><br/>JPA entities and repositories<br/>AES-GCM and PBKDF2"] -->|implements| D
    I -->|reads and writes| DB[("H2 file or PostgreSQL<br/>secrets stored as ciphertext")]
```

- `ui` only calls services and contains no business rules or SQL.
- `domain` imports no framework, so it can be tested on its own.
- `infrastructure` implements the interfaces the domain declares, so storage or crypto can be swapped without touching the rest.

### Design patterns

| Pattern | Problem it solves | Where |
| --- | --- | --- |
| **Strategy** | Audit rules differ and more will come; an if/else chain would change for every new rule. Each check is one class behind one interface. | `PasswordCheck` and its five implementations, run by `AuditService` |
| **Repository** | Services must not know SQL, JPA or the ciphertext format, and tests need storage without a database. | Interfaces in `domain.repository`, adapters in `infrastructure` |
| **Builder** | A password policy has many optional settings and must never exist half-built or too weak. `build()` validates once and returns an immutable object. | `PasswordPolicy.builder(rules)` |

## Tech stack

| | |
| --- | --- |
| Language | Java 25 |
| Build | Maven, with the Maven Wrapper (`./mvnw`) |
| Framework | Spring Boot (console only, no web server) and Spring Data JPA with Hibernate |
| Database | H2 in file mode by default, or a PostgreSQL 18 server; both with Flyway migrations |
| Crypto | JDK `javax.crypto`: AES-256-GCM, PBKDF2-HMAC-SHA256, `SecureRandom` |
| Tests | JUnit 6, Mockito, in-memory H2, and PostgreSQL in Docker through Testcontainers |
| Containers | Docker with Compose, and Kubernetes (a local [kind](https://kind.sigs.k8s.io) cluster). [ttyd](https://github.com/tsl0922/ttyd) shows the console app in the browser. |
| CI/CD | GitHub Actions: runs `./mvnw verify`, publishes the Docker image and deploys it to the cluster |

## Build and run

You need **JDK 25**. Maven is not needed, because the wrapper downloads it.

```bash
# Build and run all tests (the PostgreSQL tests need Docker and are skipped without it)
./mvnw verify

# Start the app
java -jar target/password-vault.jar
```

> **Run it in a real terminal**, not in your IDE's run window. Hidden password input needs a real console, which most IDEs don't provide.

> **Linux and WSL only.** Do not use the app in a Windows console (PowerShell or cmd). It starts there, but a Windows console handles some keys and screen codes differently:
>
> - The screen may not be cleared, so a revealed password can stay visible after you hide it.
> - **Esc** only clears the typed line, so it does not leave the add or edit form. The Enter after it keeps the value, and at the last question it saves the entry.
> - **Ctrl+D** does not quit the app.
>
> On Windows, run the app inside WSL, where all of this works.

The vault file is created at `~/.password-vault/vault.mv.db`. You can change the location with the `vault.db-path` setting. Give it without the `.mv.db` ending, which the database adds itself, and as a full path or one starting with `./` or `~/`. The database refuses a bare name such as `my-vault`, and the app then says so and stops:

```bash
# Uses (or creates) /path/to/my-vault.mv.db
java -jar target/password-vault.jar --vault.db-path=/path/to/my-vault
```

To keep the vault in a PostgreSQL server instead of a file, set these environment variables before starting the app. `vault.db-path` is then ignored. The app creates its tables itself, so an empty database is enough. An existing vault file is not moved over.

| Variable | Example |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/vault` |
| `SPRING_DATASOURCE_USERNAME` | `vault` |
| `SPRING_DATASOURCE_PASSWORD` | the password of that database user |

The app is used through numbered menus. Press **Ctrl+D** at any prompt to lock the vault and quit.

When you add or edit an entry, press **Esc** and then **Enter** at any question to go back without saving. Enter is needed because the terminal gives the app what you typed only after Enter.

Notes can have several lines, also pasted ones. Finish them with a line that is only a dot (`.`).

To let the app make a password, type **g** at "Generate a new password?". Pressing Enter at each question gives 20 characters from all four kinds (lowercase, uppercase, digits, symbols). The new password is saved without being shown; use "reveal" in the entry's details to see it. When editing, the app first asks you to type **y** to confirm, because the saved password is replaced for good; reveal it first if the website still needs it to change your password.

## Run it in containers

The vault can also run in Docker or Kubernetes, with PostgreSQL in a container of its own. The app is the same console program: `ttyd` gives it a terminal and shows that terminal in the browser. Each browser session starts the app anew.

```mermaid
flowchart LR
    B["Browser"] -->|"localhost only"| T["App container<br/>ttyd + password-vault.jar"]
    T -->|"internal network"| P["PostgreSQL container"]
    P --> V[("Volume")]
```

Both ways need a password for the database. Write one into `.env`, which git ignores:

```bash
(umask 077; echo "POSTGRES_PASSWORD=$(openssl rand -hex 24)" > .env)
```

Do this only once. PostgreSQL stores the password when it creates its data, and a new one in `.env` does not change it there.

### Docker Compose

```bash
docker compose up --build -d   # then open http://localhost:8080
docker compose down            # stops it and keeps the data; adding -v deletes the data
```

### Kubernetes

You need [kind](https://kind.sigs.k8s.io) and [kubectl](https://kubernetes.io/docs/tasks/tools/).

```bash
# Create the cluster (once)
kind create cluster --config kind-config.yaml

# Build the image and copy it into the cluster
docker build -t ghcr.io/stephanianev/password-vault:local .
kind load docker-image ghcr.io/stephanianev/password-vault:local --name vault

# Fill in the password and the image tag, and create everything in k8s/
set -a; . ./.env; set +a
export IMAGE_TAG=local
cat k8s/*.yaml | envsubst '${IMAGE_TAG} ${POSTGRES_PASSWORD}' \
  | kubectl --context kind-vault apply -f -

kubectl --context kind-vault -n vault get pods   # when both are ready: http://localhost:8081
```

The data survives restarting or deleting a Pod. `kind delete cluster --name vault` deletes it.

### Automatic deployment

Every push to `main` goes through three jobs in [build.yml](.github/workflows/build.yml). If one fails, the next ones do not start. Other branches and pull requests are only tested.

| Job | What it does | Runs on |
| --- | --- | --- |
| `verify` | Builds the app and runs all tests | GitHub |
| `image` | Builds the Docker image and publishes it as `ghcr.io/stephanianev/password-vault:<commit SHA>` | GitHub |
| `deploy` | Applies `k8s/` with the new image and waits until the new Pods run | A self-hosted runner on the computer with the cluster |

The `deploy` job needs the repository secret `POSTGRES_PASSWORD`, with the same password as the database in the cluster.

> **A self-hosted runner on a public repository is a risk.** A pull request can change the workflow and run its own commands on that computer. Require approval for all external contributors (repository settings, Actions, General) before adding a runner, and start the runner only while you need it.

### Limits of the browser version

- The connection between the browser and the app is **not encrypted**, and the master password is typed over it. That is why the page is opened only on `localhost`. Do not make it reachable from other computers.
- Only one browser tab can use the vault at a time. A second one stays empty.
- Closing or reloading the tab, or deploying a new version, ends the session. The vault is then locked, and an unsaved form is lost.
- Copying the vault file, as described under [Limits](#limits), is a backup only for the H2 file. There is no backup of the PostgreSQL data.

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
