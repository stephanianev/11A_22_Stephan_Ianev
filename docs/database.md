# Database design

**Status:** implemented by the migrations V1 and V2 · **Last updated:** 15 Dec 2026

This document expands [section 6 of the design plan](design-plan.md#6-database-and-orm) into a complete database structure. It keeps the five tables and their key columns from the plan. It adds what the plan leaves open: data types, sizes, NULL rules, constraints, delete rules and seed data. Every decision the plan did not already make is marked **(new)** and is listed again in [section 8](#8-decisions).

## Contents

1. [What the database must store](#1-what-the-database-must-store)
2. [Conceptual E/R model](#2-conceptual-er-model)
3. [Logical model](#3-logical-model)
4. [Tables in detail](#4-tables-in-detail)
5. [Keys, constraints and delete rules](#5-keys-constraints-and-delete-rules)
6. [Seed data](#6-seed-data)
7. [Migrations](#7-migrations)
8. [Decisions](#8-decisions)
9. [Extended-scope tables](#9-extended-scope-tables)

---

## 1. What the database must store

The entities come straight from the features in the design plan (3.1 and 3.3):

| Requirement | Source | Leads to |
| --- | --- | --- |
| One vault per file, unlocked by a master password that is never stored | Vault lifecycle, 7.2 | **Vault**, with the key-derivation settings and the wrapped data key |
| Credentials with title, URL, username, password and notes, all encrypted | Entry management, 6.2 | **Entry** |
| Every entry has exactly one category, and the category sets the maximum password age | Categories, old-password check | **Category**, and the relationship *belongs to* |
| Audit history keeps the score, the number of entries and a count per check, but never which entries were flagged | E1 | **Audit run** and **Check count**, with no link to Entry |

## 2. Conceptual E/R model

The conceptual model describes *what* is stored, in Chen notation. It uses the meaning of each attribute (`password`), not how it is stored (`password_enc`). Encryption is a storage detail, so it appears only in the logical model (section 3).

```mermaid
flowchart LR
    %% ---------- Entities ----------
    VLT[Vault]
    CAT[Category]
    ENT[Entry]
    RUN[Audit run]
    CNT[[Check count]]

    %% ---------- Relationships ----------
    BEL{belongs to}
    REC{{records}}

    ENT ===|N| BEL
    BEL ---|1| CAT
    RUN ===|1| REC
    REC ===|N| CNT

    %% ---------- Attributes: Vault ----------
    v1([<u>id</u>]) --- VLT
    v2([KDF algorithm]) --- VLT
    v3([KDF iterations]) --- VLT
    v4([KDF salt]) --- VLT
    v5([wrapped data key]) --- VLT
    v6([data format version]) --- VLT

    %% ---------- Attributes: Category ----------
    CAT --- c1([<u>id</u>])
    CAT --- c2([name])
    CAT --- c3([max password age in days])

    %% ---------- Attributes: Entry ----------
    e1([<u>id</u>]) --- ENT
    e2([title]) --- ENT
    e3([URL]) --- ENT
    e4([username]) --- ENT
    e5([password]) --- ENT
    e6([notes]) --- ENT
    e7([created at]) --- ENT
    e8([updated at]) --- ENT
    e9([password changed at]) --- ENT

    %% ---------- Attributes: Audit run ----------
    r1([<u>id</u>]) --- RUN
    r2([run at]) --- RUN
    r3([score]) --- RUN
    r4([entry count]) --- RUN

    %% ---------- Attributes: Check count ----------
    CNT --- k1([check type: partial key])
    CNT --- k2([finding count])
```

**How to read it**

| Shape | Meaning |
| --- | --- |
| Rectangle | Entity |
| Double-sided rectangle | Weak entity: it cannot exist, or be identified, without its owner |
| Diamond | Relationship |
| Hexagon | Identifying relationship (Chen draws a double diamond; Mermaid has no such shape) |
| Oval | Attribute; an underlined name is the key |
| Thick line | Total participation: every instance must take part |
| Thin line | Partial participation: an instance may take no part |
| 1, N | Cardinality |

### 2.1 Entities

| Entity | Kind | Key | What one instance is |
| --- | --- | --- | --- |
| Vault | Strong | `id` | The vault settings. There is at most one per database file. |
| Category | Strong | `id` (`name` is also unique) | A group of entries with one maximum password age. |
| Entry | Strong | `id`, a UUID | One stored credential. |
| Audit run | Strong | `id` | One run of the health audit. |
| Check count | Weak, owned by Audit run | Audit run + `check type` | How many findings one check produced in one run. |

### 2.2 Relationships

| Relationship | Between | Cardinality | Participation | In words |
| --- | --- | --- | --- | --- |
| belongs to | Entry, Category | N : 1 | Entry total, Category partial | Every entry belongs to exactly one category. A category may have no entries. |
| records | Audit run, Check count | 1 : N | Both total | Every run records one count per check (four in MVP-0). Every count belongs to exactly one run. |

### 2.3 Relationships that are missing on purpose

- **Vault has no relationships.** One database file is one vault, so a `vault_id` column on every table would always hold the same value and add nothing.
- **Audit run is not linked to Entry.** A link would store which entries were weak, reused or old. That would tell someone who steals the file which passwords to attack first. Findings are shown on screen and then discarded (design plan 3.1).
- **Audit run is not linked to Category.** The counts are per check, not per category.

## 3. Logical model

The logical model is the E/R model turned into tables, in crow's-foot notation. Columns marked `enc` hold only AES-GCM ciphertext; they are the highlighted columns in the plan's [ER diagram image](diagrams/er-diagram.png).

```mermaid
erDiagram
    category ||--o{ entry : "groups"
    audit_run ||--|{ audit_check_count : "records"

    vault_meta {
        int id PK "always 1"
        varchar kdf_algorithm
        int kdf_iterations
        varbinary kdf_salt
        varbinary wrapped_dek "enc"
        int schema_version "data format version"
    }

    category {
        bigint id PK
        varchar name UK
        int max_password_age_days
    }

    entry {
        uuid id PK "created by the app"
        bigint category_id FK
        varbinary title_enc "enc"
        varbinary url_enc "enc"
        varbinary username_enc "enc"
        varbinary password_enc "enc"
        varbinary notes_enc "enc"
        timestamptz created_at
        timestamptz updated_at
        timestamptz password_changed_at
    }

    audit_run {
        bigint id PK
        timestamptz run_at
        int score "0 to 100"
        int entry_count "at least 1"
    }

    audit_check_count {
        bigint id PK
        bigint run_id FK, UK
        varchar check_type UK
        int finding_count "0 or more"
    }
```

**From conceptual to logical:**

- *belongs to* (N : 1) becomes the foreign key `entry.category_id`. It is `NOT NULL` because Entry takes part totally.
- *records* (1 : N, identifying) becomes the foreign key `audit_check_count.run_id`. The weak entity's key, run + check type, becomes the unique pair `(run_id, check_type)`. The plan also gives the table its own `id`, so JPA can map it with a simple primary key.

## 4. Tables in detail

Types are H2 2.x names. `NN` means `NOT NULL`.

### 4.1 `vault_meta`

The key-derivation settings and the wrapped data key. The table is empty until a vault is created, then holds exactly one row.

| Column | Type | Null | Constraint | Meaning |
| --- | --- | --- | --- | --- |
| `id` | `INTEGER` | NN | PK, `CHECK (id = 1)` **(new)** | Always 1, so a second row is impossible |
| `kdf_algorithm` | `VARCHAR(50)` | NN | | JDK name, `PBKDF2WithHmacSHA256` |
| `kdf_iterations` | `INTEGER` | NN | `CHECK (kdf_iterations > 0)` | About 600,000 |
| `kdf_salt` | `VARBINARY(32)` | NN | | Random salt, 16 bytes today; room for a longer one with Argon2id |
| `wrapped_dek` | `VARBINARY(64)` | NN | | Nonce (12) + encrypted 32-byte data key + tag (16) = 60 bytes |
| `schema_version` | `INTEGER` | NN | `CHECK (schema_version > 0)` | Version of the encrypted data format, starts at 1. Not the SQL schema version, which Flyway tracks. |

**Why `CHECK (id = 1)`:** the plan says "exactly one row". The check lets the database enforce that instead of trusting the code. A second "create vault" fails with a constraint error instead of quietly creating a second data key.

### 4.2 `category`

| Column | Type | Null | Constraint | Meaning |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | NN | PK, identity | |
| `name` | `VARCHAR(50)` | NN | `UNIQUE` | Shown to the user, stored in plain text |
| `max_password_age_days` | `INTEGER` | NN | `CHECK (max_password_age_days >= 1)` | Used by the old-password check. E5 requires at least 1 day. |

**General has the fixed id 1 (new).** The app needs to find General as the default category and, in E5, as the category that cannot be deleted. A fixed id is simpler and safer than looking it up by name.

### 4.3 `entry`

| Column | Type | Null | Constraint | Meaning |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | NN | PK | Created by the app *before* the first encryption, because it is part of each field's associated data (design plan 6.2) |
| `category_id` | `BIGINT` | NN | FK → `category(id)`, `ON DELETE RESTRICT` | |
| `title_enc` | `VARBINARY(2048)` | NN | | Encrypted title |
| `url_enc` | `VARBINARY(2048)` | NN | | Encrypted URL, may be an encrypted empty string |
| `username_enc` | `VARBINARY(2048)` | NN | | Encrypted username, may be an encrypted empty string |
| `password_enc` | `VARBINARY(2048)` | NN | | Encrypted password |
| `notes_enc` | `VARBINARY(16384)` | NN | | Encrypted notes, may be an encrypted empty string |
| `created_at` | `TIMESTAMP(6) WITH TIME ZONE` | NN | | |
| `updated_at` | `TIMESTAMP(6) WITH TIME ZONE` | NN | | Changes on every edit |
| `password_changed_at` | `TIMESTAMP(6) WITH TIME ZONE` | NN | | Changes only when the password changes; read by the old-password check |

**Why every `_enc` column is `NOT NULL`:** the plan encrypts empty optional fields too, so every column always holds a ciphertext and the code never has to handle a missing value. This does not hide which fields are empty: an encrypted empty field is always exactly 28 bytes long, so its length shows it (D7 in [section 8](#8-decisions)).

**Column sizes (new).** AES-GCM adds 28 bytes to the plaintext (12-byte nonce, 16-byte tag), and one character takes up to 4 bytes in UTF-8. So the app limits input length and the columns fit the worst case:

| Field | Input limit | Largest ciphertext | Column |
| --- | --- | --- | --- |
| title, URL, username, password | 500 characters | 500 × 4 + 28 = 2,028 bytes | `VARBINARY(2048)` |
| notes | 4,000 characters | 4,000 × 4 + 28 = 16,028 bytes | `VARBINARY(16384)` |

**Why `TIMESTAMP WITH TIME ZONE`:** the Java side uses `Instant`, an exact moment in time, and Hibernate 7 (the version that comes with Spring Boot 4.2) maps `Instant` to this type on H2. A plain `TIMESTAMP` does not store the time zone, so the same value could be read as a different moment after the computer's time zone changes. Hibernate's start-up check (`ddl-auto=validate`) would not catch that mistake, because it accepts a plain `TIMESTAMP` too.

### 4.4 `audit_run`

Written only once E1 is built, but created in MVP-0 (design plan 6.1).

| Column | Type | Null | Constraint | Meaning |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | NN | PK, identity | |
| `run_at` | `TIMESTAMP(6) WITH TIME ZONE` | NN | | When the audit ran |
| `score` | `INTEGER` | NN | `CHECK (score BETWEEN 0 AND 100)` | Vault score |
| `entry_count` | `INTEGER` | NN | `CHECK (entry_count >= 1)` | An empty vault is never audited, so a saved run has at least one entry |

### 4.5 `audit_check_count`

| Column | Type | Null | Constraint | Meaning |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | NN | PK, identity | |
| `run_id` | `BIGINT` | NN | FK → `audit_run(id)`, `ON DELETE CASCADE` | |
| `check_type` | `VARCHAR(50)` | NN | `UNIQUE (run_id, check_type)` **(new)** | `WEAK_PASSWORD`, `REUSED_PASSWORD`, `OLD_PASSWORD` or `USERNAME_IN_PASSWORD` |
| `finding_count` | `INTEGER` | NN | `CHECK (finding_count >= 0)` | 0 is stored too, so the trend has no gaps |

**Why there is no `CHECK (check_type IN (...))`:** the plan keeps `checkType` a String so that a new check is one new class and nothing else (design plan 7.3). A list of allowed values in the database would need a migration for every new check.

## 5. Keys, constraints and delete rules

| Foreign key | On delete | Why |
| --- | --- | --- |
| `entry.category_id` → `category.id` | `RESTRICT` (H2's default) | A category that still has entries must not disappear. In E5, `CategoryService` first moves the entries to General and only then deletes the category. If the code forgets the first step, the database refuses the delete instead of orphaning entries. |
| `audit_check_count.run_id` → `audit_run.id` | `CASCADE` | A count means nothing without its run. This matches `cascade = ALL, orphanRemoval = true` on the JPA side (design plan 6.4). |

**Indexes.** Every primary key and unique constraint gets an index automatically. H2 also creates an index for each foreign key, so `findByCategoryId(...)` and loading a run's counts are already fast. No extra indexes are needed for a personal vault.

**What the database does not check.** Some rules span tables or need decrypted data, so the code enforces them:

- `finding_count` is at most the run's `entry_count` (each check flags an entry at most once).
- Title and password are not empty. The database only sees ciphertext, which is never empty.

## 6. Seed data

Created by a Flyway migration, so every new vault starts with them.

| `id` | `name` | `max_password_age_days` |
| --- | --- | --- |
| 1 | General | 365 |
| 2 | Work | 180 |
| 3 | Finance | 90 |

The seed inserts these ids explicitly. H2 does not move an identity column past explicitly inserted values, so the migration must also restart the identity at 4. Without that, the first custom category (E5) would get id 1 and fail with a duplicate-key error.

`vault_meta` is not seeded. Its row is written when the user creates the vault.

## 7. Migrations

Flyway scripts in `src/main/resources/db/migration`:

| File | Contents |
| --- | --- |
| `V1__create_schema.sql` | All five tables, with the constraints above |
| `V2__seed_categories.sql` | The three categories and the identity restart |

Hibernate runs with `ddl-auto=validate`, so it checks the entities against these tables at start-up and never changes them.

## 8. Decisions

These fill gaps in the design plan. None of them changes anything the plan already says. All were approved on 7 Dec 2026.

| # | Decision | Reason |
| --- | --- | --- |
| D1 | `vault_meta.id` is always 1, enforced by `CHECK (id = 1)` | The database guarantees "at most one vault" |
| D2 | General has the fixed id 1 | One stable way to find the default, undeletable category |
| D3 | Input limits of 500 characters per field and 4,000 for notes, with the column sizes in 4.3 | Every column needs a size, and the size must fit the largest ciphertext |
| D4 | `UNIQUE (run_id, check_type)` | The weak entity's real key: one count per check per run |
| D5 | `RESTRICT` on categories, `CASCADE` on check counts | Section 5 |
| D6 | Timestamps are `TIMESTAMP WITH TIME ZONE`, `Instant` in Java | Stores an exact moment, and is the type Hibernate itself chooses for `Instant` (4.3) |

| D7 | Field lengths stay visible and are documented, not padded | See below |

**D7: field lengths are visible in the file.** AES-GCM does not hide length, so `password_enc` is always the password's length in bytes plus 28. Someone who steals the file can see which passwords are short, and short passwords are often the weak ones. This is accepted as a known limit and listed under "Still readable in the file" in the design plan (sections 2 and 6.2) and in the README.

Padding every password to a fixed size before encrypting would hide the length, but it was left out to keep MVP-0 small. If it is added later, the encrypted data format changes, so `schema_version` goes up to 2.

## 9. Extended-scope tables

Not created in MVP-0. Each gets its own Flyway migration when its feature is built.

| Table | Feature | Relationship | Notes |
| --- | --- | --- | --- |
| `password_history` | E7 | N : 1 to `entry`, weak entity, `ON DELETE CASCADE` | `id`, `entry_id`, `password_enc`, `replaced_at`. The associated data must include the history row's own id, so an old password cannot be copied back into the current one. |
| `tag` | E10 | M : N to `entry` through `entry_tag` | `tag(id, name UNIQUE)` |
| `entry_tag` | E10 | Join table | `(entry_id, tag_id)` is the primary key. Both foreign keys `ON DELETE CASCADE`. |
