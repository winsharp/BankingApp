# Console Banking Application

A console-based Java banking application that supports customer registration,
account management, deposits, withdrawals, transfers, and transaction
history — backed by **either PostgreSQL or MongoDB**, selected entirely
through configuration.

## Table of Contents

- [Purpose](#purpose)
- [Features](#features)
- [Technologies Used](#technologies-used)
- [Architecture](#architecture)
- [Database Designs](#database-designs)
- [Configuration](#configuration)
- [Setup and Run Instructions](#setup-and-run-instructions)
- [Running Tests](#running-tests)
- [DAO Implementation](#dao-implementation)
- [Database Selection Process](#database-selection-process)
- [Known Limitations](#known-limitations)
- [Optional Enhancements Completed](#optional-enhancements-completed)

## Purpose

This project is a backend-focused banking system operated entirely through
a command-line interface. It demonstrates a layered Java architecture, the
DAO design pattern, and the ability to swap between a relational database
(PostgreSQL) and a document database (MongoDB) without touching business
logic, service code, or the console menus.

## Features

- Customer registration and login with salted, hashed password storage
- Profile updates (full name, email)
- Opening checking and savings accounts
- Viewing all accounts and their balances
- Closing an account (only allowed once its balance is zero)
- Deposits and withdrawals, with overdraft prevention
- Transfers between any two accounts (own accounts or another customer's),
  treated as a single all-or-nothing operation
- Transaction history with filtering by type and/or date range
- Every transaction records its amount, type, timestamp, and the account
  balance immediately after it was applied
- Runs against PostgreSQL or MongoDB, chosen by one configuration value
- Clear, human-readable error messages for invalid input, missing records,
  unauthorized access, insufficient funds, and database failures

## Technologies Used

| Purpose            | Technology                     |
|---------------------|--------------------------------|
| Language            | Java 17                        |
| Build tool           | Maven                          |
| Relational database  | PostgreSQL (via JDBC)          |
| Document database     | MongoDB (via MongoDB Java Driver, sync) |
| Testing              | JUnit 5 (+ Mockito for future use) |
| Version control       | Git / GitHub                   |

## Architecture

The application follows a layered architecture. Dependencies only ever
point "downward" — the presentation layer depends on the service layer,
which depends on DAO interfaces, never the other way around.

```
com.bank
├── Main.java                     # wires everything together at startup
├── config/                       # Configuration layer
│   ├── DatabaseConfig.java       # loads application.properties + env overrides
│   ├── DatabaseType.java         # POSTGRES | MONGO
│   └── DaoFactory.java           # the single seam that picks DAO implementations
├── model/                        # Model layer
│   ├── Customer.java
│   ├── Account.java / AccountType.java / AccountStatus.java
│   └── Transaction.java / TransactionType.java
├── dao/                          # Data Access layer
│   ├── CustomerDao.java / AccountDao.java / TransactionDao.java  (interfaces)
│   ├── DaoException.java
│   ├── postgres/                 # JDBC implementations
│   └── mongo/                    # MongoDB Java Driver implementations
├── service/                      # Service layer
│   ├── AuthService.java
│   ├── AccountService.java
│   ├── TransactionService.java
│   ├── PasswordHasher.java
│   └── exceptions/                # checked, business-meaningful exceptions
└── presentation/                 # Presentation layer
    ├── ConsoleApp.java
    └── ConsoleInput.java
```

**Presentation layer** (`presentation/`) only prints menus, reads and
validates raw console input, and calls the service layer. It never touches
a DAO or a SQL/Mongo query directly.

**Service layer** (`service/`) owns all banking rules: validation, account
ownership checks, account-status checks, overdraft prevention, and
coordinating multi-step operations like transfers. It depends only on the
`CustomerDao` / `AccountDao` / `TransactionDao` **interfaces**, never on a
concrete PostgreSQL or MongoDB class.

**Data access layer** (`dao/`) defines the interfaces and provides two
implementations of each — one for PostgreSQL, one for MongoDB — that both
satisfy the exact same contract.

**Model layer** (`model/`) is plain, encapsulated Java objects with no
database-specific annotations or logic.

**Configuration layer** (`config/`) reads `db.type` from
`application.properties` (or an environment variable) and is the *only*
class in the codebase that is allowed to import both
`com.bank.dao.postgres.*` and `com.bank.dao.mongo.*`.

## Database Designs

### PostgreSQL (relational)

Three normalized tables with foreign keys — see
[`src/main/resources/schema.sql`](src/main/resources/schema.sql):

- `customers (id, username UNIQUE, password_hash, full_name, email, created_at)`
- `accounts (id, customer_id -> customers.id, type, balance, status, created_at)`
- `transactions (id, account_id -> accounts.id, related_account_id -> accounts.id, type, amount, resulting_balance, timestamp, description)`

`related_account_id` links the two ledger rows created for a transfer
(`TRANSFER_OUT` on the source account, `TRANSFER_IN` on the destination).

### MongoDB (document)

Three collections, mirroring the relational design with references rather
than embedding:

- **`customers`**: `{ _id, username (unique index), passwordHash, fullName, email, createdAt }`
- **`accounts`**: `{ _id, customerId, type, balance (Decimal128), status, createdAt }`, indexed on `customerId`
- **`transactions`**: `{ _id, accountId, relatedAccountId, type, amount (Decimal128), resultingBalance (Decimal128), timestamp, description }`, indexed on `{ accountId, timestamp }`

**Why references instead of embedding:** accounts and transactions were
kept as their own collections rather than nested inside the customer
document. An account is read, updated, and queried independently of its
owner far more often than the two are read together, and an active
account's transaction history grows without bound — embedding it would
eventually risk MongoDB's 16MB per-document limit. Using `Decimal128` for
all monetary fields avoids the floating-point rounding problems a plain
`double` would introduce, matching PostgreSQL's `NUMERIC(19,2)`.

## Configuration

All database configuration lives in
[`src/main/resources/application.properties`](src/main/resources/application.properties):

```properties
# postgres | mongo
db.type=postgres

postgres.host=localhost
postgres.port=5432
postgres.database=bank_app
postgres.user=bank_app
postgres.password=CHANGE_ME

mongo.uri=mongodb://localhost:27017
mongo.database=bank_app
```

Any value can be overridden with an environment variable instead of
editing the file — useful for keeping real credentials out of source
control:

| Environment variable | Overrides           |
|-----------------------|----------------------|
| `DB_TYPE`             | `db.type`            |
| `DB_HOST`              | `postgres.host`       |
| `DB_PORT`              | `postgres.port`       |
| `DB_NAME`              | `postgres.database`   |
| `DB_USER`              | `postgres.user`       |
| `DB_PASSWORD`          | `postgres.password`   |
| `MONGO_URI`            | `mongo.uri`           |
| `MONGO_DATABASE`        | `mongo.database`      |

You can also create an untracked
`src/main/resources/application-local.properties` with real local values —
it's listed in `.gitignore` and is loaded after `application.properties`,
so it wins. **No real credentials are committed to this repository.**

## Setup and Run Instructions

### Prerequisites

- JDK 17+
- Maven 3.8+
- PostgreSQL 13+ **or** MongoDB 6+ (whichever backend you plan to use)

### 1. Clone and configure

```bash
git clone <this-repo-url>
cd bank-console-app
```

Edit `src/main/resources/application.properties` (or set environment
variables) with your database connection details, and choose `db.type`.

### 2a. If using PostgreSQL

Create the database and run the schema:

```bash
createdb bank_app
psql -d bank_app -f src/main/resources/schema.sql
```

### 2b. If using MongoDB

No schema step is required — collections and indexes are created
automatically on first use. Just make sure a MongoDB instance is running
and reachable at `mongo.uri`.

### 3. Build

```bash
mvn clean package
```

This produces a runnable, dependency-bundled jar at
`target/bank-console-app.jar`.

### 4. Run

```bash
java -jar target/bank-console-app.jar
```

Or, during development, without building a jar:

```bash
mvn compile exec:java -Dexec.mainClass=com.bank.Main
```

## Running Tests

```bash
mvn test
```

The service layer is tested against **in-memory fake DAOs**
(`src/test/java/com/bank/dao/fake/`) rather than a live database, so the
full test suite runs without PostgreSQL or MongoDB installed at all.
Coverage includes:

- Registration validation and duplicate-username rejection
- Login success/failure
- Account opening, ownership enforcement, and closure rules
- Deposits, withdrawals, and overdraft prevention
- Transfers, including that a failed transfer leaves balances unchanged
  (compensation/rollback behavior)
- Transaction history filtering

## DAO Implementation

Every database operation the service layer needs is defined once, as an
interface, in `com.bank.dao`:

```java
public interface AccountDao {
    Account create(Account account) throws DaoException;
    Optional<Account> findById(String id) throws DaoException;
    List<Account> findByCustomerId(String customerId) throws DaoException;
    void update(Account account) throws DaoException;
}
```

`com.bank.dao.postgres.PostgresAccountDao` and
`com.bank.dao.mongo.MongoAccountDao` both implement this interface and are
expected to behave identically from the caller's point of view — same
inputs, same outputs, same exceptions. All database-specific exceptions
(`SQLException`, `MongoException`) are caught inside the DAO and re-thrown
as the shared, checked `DaoException`, so the service layer never needs to
import JDBC or Mongo driver types.

## Database Selection Process

`DaoFactory` (in `config/`) is the **only** class in the codebase allowed
to reference both `dao.postgres.*` and `dao.mongo.*` classes:

```java
public AccountDao getAccountDao() {
    return switch (databaseType) {
        case POSTGRES -> new PostgresAccountDao();
        case MONGO -> new MongoAccountDao();
    };
}
```

`Main.java` asks `DaoFactory` for DAOs once at startup and builds the
service layer on top of them. Switching databases means changing one line
in `application.properties` (`db.type=postgres` -> `db.type=mongo`) and
rebuilding — no changes to `service/`, `presentation/`, or `model/` are
required.

## Known Limitations

- **Transfer atomicity is best-effort, not transactional.** A transfer
  debits the source account and, if the credit to the destination account
  then fails, the service layer attempts to compensate by crediting the
  source back. This is not equivalent to a true atomic transaction (a
  crash between the failed credit and the compensating credit could still
  leave the ledger inconsistent). A production system should wrap this in
  a JDBC transaction (PostgreSQL) or a multi-document session transaction
  (MongoDB replica set) instead.
- **No optimistic/pessimistic locking on balance updates.** Two concurrent
  operations against the same account could race. Adding a `version`
  column (optimistic locking) or `SELECT ... FOR UPDATE` (PostgreSQL) /
  a filtered `findOneAndUpdate` (MongoDB) would close this gap.
- **Password hashing uses salted SHA-256**, not a purpose-built,
  intentionally-slow algorithm like bcrypt/argon2. Adequate for this
  project's scope; not recommended as-is for a real production system.
- **No session/token-based authentication** — login simply returns the
  authenticated `Customer` object for the duration of the console session.
- **MongoDB implementation has not been run against a live MongoDB
  instance in this environment** (no network access was available while
  scaffolding); it was written and reviewed against the same contract as
  the PostgreSQL implementation, but should be exercised against a real
  MongoDB instance before being considered fully verified.

## Optional Enhancements Completed

- Transaction history filtering by both type **and** date range
  simultaneously
- Environment-variable configuration overrides, so credentials never need
  to be edited into `application.properties` directly
- A single-jar, dependency-bundled build (`maven-shade-plugin`) so the app
  can be run with one `java -jar` command
- In-memory fake DAOs enabling full service-layer test coverage without
  any live database
