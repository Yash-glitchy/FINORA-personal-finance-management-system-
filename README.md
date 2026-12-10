# Finora — Personal Finance Management Platform

Finora is a Java Swing desktop application for tracking personal income, expenses, budgets, and savings goals. It uses JDBC with an H2 in-memory database. The application seeds demonstration accounts and records when it starts. Closing the application shuts down the database and removes the session data.

This is an academic demonstration project for a Java and JDBC review. It is not a banking product and does not connect to financial institutions.

## Problem statement

People often track spending, budgets, and savings goals in separate places. Finora brings those records into one desktop workspace with a monthly overview and reports. Its administrator area demonstrates account management, role checks, application preferences, and security event logging.

## Project objectives

- Demonstrate encapsulated domain models, inheritance, polymorphism, interfaces, custom exceptions, collections, streams, and generics.
- Implement a working Swing interface backed by H2 through JDBC and DAO classes.
- Keep database work off Swing's event dispatch thread.
- Calculate monetary totals with `BigDecimal` and retain the currency code on each financial record.
- Enforce account ownership in the service layer and separate administrator operations from regular user operations.
- Keep all application records temporary.

## Features

### Regular user

- Register, sign in, and sign out.
- View recorded-to-date income, expenses, and balance alongside current-month budgets, savings progress, category spending, and recent transactions.
- Create, edit, search, filter, sort, and delete income and expense transactions.
- Filter transaction dates with `YYYY-MM-DD` start and end values.
- Create and manage budgets. Spending is calculated from expense transactions in the same category, currency, and date range. A configurable utilization threshold adds a warning label.
- Create and manage savings goals, update saved amounts, and view completion or overdue status.
- Update profile information and preferred currency after confirming the current password.
- Review monthly and category reports.

### Administrator

- View account and session activity totals.
- Create, search, filter, edit, activate, deactivate, and delete accounts.
- Preserve at least one active administrator and prevent the signed-in administrator from deleting or disabling their own account.
- Set the default currency, supported currency codes, budget warning threshold, password minimum length, and a session-timeout preference.
- Review security and application activity events.
- See high-level financial activity grouped by currency without a transaction-by-transaction view of other users' records.

### Currency behavior

Finora supports INR, USD, EUR, GBP, and AED. Amounts use `BigDecimal`, and financial rows store their own currency code. Changing a user's preferred currency does not convert older amounts. Reports and dashboard totals group by the selected currency. No exchange rates or currency conversion are provided.

## Technology stack

| Area | Technology |
| --- | --- |
| Language | Java 17 |
| Desktop UI | Java Swing |
| Database | H2 2.3.232, in-memory mode |
| Database access | JDBC, `PreparedStatement`, try-with-resources |
| Build | Maven |
| Tests | JUnit 5 |
| Concurrency | `SwingWorker`, synchronized dashboard cache |

The dashboard category visualization uses Java2D within Swing; the project does not require a separate chart library.

## Requirements

- JDK 17 or newer
- Apache Maven 3.9 or newer
- Windows, macOS, or Linux with a graphical desktop session

The application interface is Java Swing. It does not use a browser or web front end.

## Build and run

The ready-to-run, self-contained JAR with the visible sign-in credentials is at `dist/finora-1.0.0-login-page.jar`. With JDK 17 or newer installed, run it from the `Finora` directory:

```powershell
java -jar dist/finora-1.0.0-login-page.jar
```

To build from source, open a terminal in the `Finora` project directory:

```powershell
mvn clean test
mvn clean package
java -jar target/finora-1.0.0.jar
```

On Windows, after building, you can also double-click `run-finora.bat`. It launches the bundled JAR using the `java` command on your `PATH`; JDK 17 or newer is required.

For development, Maven can also launch the main class directly:

```powershell
mvn exec:java
```

The shaded JAR includes H2 and starts at `com.finora.Main`. Maven resolves dependencies on the first source build. The checked-in JAR is provided for convenient local demonstration; rebuild it after source changes with `mvn clean package`.

**Verification status for this handoff:** `mvn clean package` completed on JDK 17.0.20.1 and Maven 3.9.16 with 12 tests passing (0 failures, 0 errors, 0 skipped). The standalone JAR is rebuilt from this source at `target/finora-1.0.0.jar`.

## Review 2 materials

- [Project audit and implementation status](PROJECT_AUDIT.md)
- [Review 2 evaluation checklist](REVIEW2_CHECKLIST.md)
- [Database ER diagram and constraints](docs/database/ERD.md)
- [Importable H2 schema](docs/database/finora_schema.sql)
- [Presentation content and speaker notes](PRESENTATION_GUIDE.md)
- [Demo walkthrough script](GUVI_DEMO_SCRIPT.md)
- [Existing Review 2 PowerPoint draft](Finora_GUVI_Review.pptx) (replace its screenshot placeholders before presenting)
- Team: Galgotias University, School of AI — Yash Chaudhary, Vishal Verma, Aditya Raj, Aayush Kumar. Roll numbers were not provided.

## Demonstration accounts

Finora seeds one regular demo user and one administrator. Both use the fixed demo password `password`, which is displayed beside each account on the main sign-in page under **Current demo logins**. Select and copy the credentials you need from that panel. The app hashes passwords before database storage. This shared password is intentionally simple for a local college demo; do not use it for real accounts or reuse it elsewhere.

| Demo account | Sign-in email | Role and access |
| --- | --- | --- |
| User | `user@demo` | Password: `password`. Regular user: Dashboard, Transactions, Budgets, Goals, Reports, and Profile. Includes sample personal finance records. |
| Admin | `admin@demo` | Password: `password`. Administrator: Dashboard, Users, Reports, Security, Settings, and Profile. Can manage accounts and application preferences. |

### Sign-in steps

1. Start Finora with `run-finora.bat` or `java -jar dist/finora-1.0.0-login-page.jar`.
2. Read or copy the email and current password from the **Current demo logins** panel on the sign-in page.
3. Enter that email and password in the sign-in fields, then select **Sign in**.
4. To switch roles, select **Sign out** and use the other account's email with password `password`.

The same demo password is used each time the app starts. Do not use it for real accounts. Avoid including the sign-in page in public screenshots or presentation materials. Newly registered accounts have the regular-user role; the seeded admin account is for demonstrating administrator pages.

## Architecture

The UI calls services. Services validate user input and permissions. DAOs execute SQL with JDBC. `DatabaseManager` creates the schema and seeds the demonstration data.

```mermaid
flowchart LR
  UI[Java Swing UI] --> S[Service layer]
  S --> DAO[DAO and repository layer]
  DAO --> JDBC[JDBC]
  JDBC --> H2[(H2 in-memory database)]
  S --> SEC[Password hashing and authorization]
  UI --> BG[SwingWorker background tasks]
  BG --> S
```

### Database tables

| Table | Purpose | Key relationship |
| --- | --- | --- |
| `users` | Account, role, status, password hash, preferred currency | Parent of transactions, budgets, and goals |
| `transactions` | Income and expense records with amount and currency | `user_id` references `users` |
| `budgets` | Category spending limits with date range and currency | `user_id` references `users` |
| `financial_goals` | Target amount, saved amount, deadline, and status | `user_id` references `users` |
| `application_settings` | Default currency and local policy preferences | Application-wide key/value rows |
| `security_logs` | Login, account, transaction, and settings events | Nullable `actor_user_id` references `users`; `ON DELETE SET NULL` keeps audit history |

Foreign keys cascade when a user is deleted from transactions, budgets, and goals. The actor reference in `security_logs` is cleared while its historical email/event stays. Database constraints protect currencies, role/status values, positive transaction/budget/goal targets, non-negative saved amounts, transaction types, goal status, and budget date order. See the ERD for columns and cardinality.

### JDBC and DAO design

- `DatabaseManager` creates the H2 schema, opens JDBC connections, seeds demo rows, and sends H2's `SHUTDOWN` command at exit.
- `UserDAO` implements the `UserRepository` contract.
- `TransactionDAO`, `BudgetDAO`, `FinancialGoalDAO`, `SettingsDAO`, and `SecurityLogDAO` keep SQL outside Swing components.
- DAOs use parameterized statements, generated keys, `ResultSet`, try-with-resources, and `DatabaseOperationException` for database errors.
- Financial totals use SQL aggregation or Java `BigDecimal`; no `float` or `double` is used for money.

### Object-oriented concepts in the source

- **Encapsulation:** `BaseUser` keeps account data private and exposes controlled methods.
- **Inheritance and polymorphism:** `Admin` and `RegularUser` extend `BaseUser` and override `getRole()` and `canManageUsers()`.
- **Abstraction and interfaces:** `UserRepository` defines account operations; Swing pages depend on services rather than SQL.
- **Exceptions:** `ValidationException`, `AuthenticationException`, `AuthorizationException`, and `DatabaseOperationException` distinguish common failure types.
- **Collections and generics:** the application uses typed lists, maps, sets, and generic Swing models to hold rows, category totals, reports, and filters.
- **Streams:** report and category data use stream filtering, grouping, mapping, and reductions.
- **Synchronization:** `DashboardService` synchronizes access to its shared per-user summary cache. Financial writes invalidate the affected user's cached summary.
- **Multithreading:** Swing pages use `SwingWorker` for dashboard, table, and report operations. UI updates run from `done()` on the Swing event dispatch thread.

## Project structure

```text
Finora/
├── .gitignore
├── pom.xml
├── README.md
├── PROJECT_AUDIT.md
├── REVIEW2_CHECKLIST.md
├── PRESENTATION_GUIDE.md
├── GUVI_DEMO_SCRIPT.md
├── Finora_GUVI_Review.pptx      PowerPoint file; replace screenshot placeholders
├── dist/finora-1.0.0-login-page.jar runnable shaded JAR, includes H2
├── run-finora.bat               Windows launcher for the shaded JAR
├── docs/
│   ├── database/ERD.md
│   ├── database/finora_schema.sql
│   └── screenshots/README.md
└── src/
    ├── main/java/com/finora/
    │   ├── Main.java
    │   ├── config/                 application constants and currencies
    │   ├── dao/                    JDBC repositories and DAOs
    │   ├── database/               H2 schema, seed data, shutdown
    │   ├── exception/              domain and database exceptions
    │   ├── model/                  users, finance records, report DTOs
    │   ├── security/               PBKDF2 password hashing
    │   ├── service/                authentication, finance, admin, reports
    │   ├── ui/                     Swing authentication and role-based pages
    │   └── util/                   currency formatting
    └── test/java/com/finora/
        ├── database/DatabaseSchemaTest.java
        └── service/
            ├── AuthServiceTest.java
            ├── AuthorizationTest.java
            └── FinanceServiceTest.java
```

## Open in an IDE

1. Open the `Finora` directory in IntelliJ IDEA, Eclipse, or another Maven-capable Java IDE.
2. Import or reload the project as a Maven project.
3. Set the project SDK to Java 17 or newer.
4. Run `com.finora.Main` or the `exec:java` Maven goal.
5. Run the JUnit tests from the IDE or with `mvn test`.

## Screenshots

No screenshot files are in the repository yet. Capture the running app and save authenticated dashboard, transaction/budget, and administrator views under `docs/screenshots/`; see the presentation guide for the slide plan. Do not use mock screens as evidence of a running app, and do not capture the sign-in screen with the demo password visible.

## Testing

Included test coverage targets:

- Login validation, registration, duplicate email rejection, and role behavior
- Expense insertion, budget calculation, goal completion, and invalid monetary amounts
- Cross-account transaction ownership checks
- Currency code display
- Concurrent dashboard summary loads
- Regular-user denial of administrator reports and user listing; demoted-admin and deactivated-user stale-session rejection
- Unsupported-currency database constraint, user-delete cascade and audit-history behavior, and batched settings DAO writes

The test classes initialize and shut down the in-memory database around each test. The handoff run reported 12 tests, 0 failures, 0 errors, and 0 skipped.

## Temporary storage and limitations

- Application records exist only in the `jdbc:h2:mem:finora` database for the current process.
- Finora shuts down H2 when the window closes and also registers a JVM shutdown hook. Do not change the URL to an H2 file URL if temporary data is a requirement.
- The application creates its database and seeds demo accounts and sample finance records automatically at startup. No external database file is needed to run it.
- `docs/database/finora_schema.sql` contains the actual H2 table and index definitions for review or optional import into a separate H2 database. It contains schema only; the app seeds `user@demo` and `admin@demo` with password `password`, plus sample finance records, at startup. For an optional persistent H2 database, connect to `jdbc:h2:~/finora-review` with user `sa` and a blank password in H2 Console, then run `RUNSCRIPT FROM 'C:/path/to/Finora/docs/database/finora_schema.sql';`. This separate database is not used by the application.
- No financial institution integration, cloud sync, exchange-rate lookup, or actual currency conversion exists.
- The password policy is enforced locally with salted PBKDF2 hashes. The stored session-timeout preference is not wired to automatic idle sign-out.
- The dark appearance is fixed. The application is an academic local demonstration, not an audited security product.
- Application font rendering and exact layout can vary by operating system and installed fonts.

## Public GitHub preparation

Before publishing, run `mvn clean test` and record the actual result, launch the app and capture genuine screenshots, and confirm `target/`, IDE files, logs, and personal data remain excluded by `.gitignore`. The distributable JAR in `dist/` and the PowerPoint file are included intentionally. The fixed `password` is a public demo credential and must never be reused for a real account.
