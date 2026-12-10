# Finora database design

Finora creates the following H2 schema at startup in `DatabaseManager.initialize()`. The database is in memory (`jdbc:h2:mem:finora`), so records last only while the application process is open.

The matching importable DDL is provided in [`finora_schema.sql`](finora_schema.sql). It creates the tables, constraints, and indexes only; Finora seeds fresh demo users and sample records when the application starts.

```mermaid
erDiagram
    USERS ||--o{ TRANSACTIONS : owns
    USERS ||--o{ BUDGETS : plans
    USERS ||--o{ FINANCIAL_GOALS : tracks
    USERS o|--o{ SECURITY_LOGS : actor
    APPLICATION_SETTINGS {
        varchar setting_key PK
        varchar setting_value
        timestamp updated_at
    }
    USERS {
        bigint user_id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar role
        varchar status
        varchar preferred_currency
    }
    TRANSACTIONS {
        bigint transaction_id PK
        bigint user_id FK
        varchar description
        decimal amount
        varchar currency_code
        varchar category
        date transaction_date
        varchar transaction_type
        varchar notes
    }
    BUDGETS {
        bigint budget_id PK
        bigint user_id FK
        varchar name
        varchar category
        decimal amount
        varchar currency_code
        date start_date
        date end_date
    }
    FINANCIAL_GOALS {
        bigint goal_id PK
        bigint user_id FK
        varchar name
        varchar description
        decimal target_amount
        decimal saved_amount
        varchar currency_code
        date deadline
        varchar status
    }
    SECURITY_LOGS {
        bigint log_id PK
        bigint actor_user_id FK "nullable; ON DELETE SET NULL"
        varchar actor_email
        varchar event_type
        varchar detail
        timestamp created_at
    }
```

## Keys and integrity rules

| Table | Primary key | Foreign keys and constraints |
| --- | --- | --- |
| `users` | `user_id` | Unique `email`; role is `ADMIN` or `USER`; status is `ACTIVE` or `INACTIVE`; currency is one of `INR`, `USD`, `EUR`, `GBP`, `AED`. |
| `transactions` | `transaction_id` | `user_id` references `users.user_id` with `ON DELETE CASCADE`; amount is positive; transaction type is `INCOME` or `EXPENSE`; currency is restricted to the supported codes. |
| `budgets` | `budget_id` | `user_id` references `users.user_id` with `ON DELETE CASCADE`; amount is positive; end date cannot be before start date; currency is restricted to the supported codes. |
| `financial_goals` | `goal_id` | `user_id` references `users.user_id` with `ON DELETE CASCADE`; target is positive; saved amount is non-negative; status is `IN_PROGRESS`, `COMPLETED`, or `OVERDUE`. |
| `application_settings` | `setting_key` | Independent key/value table. Settings are stored as strings and validated by services before writes. |
| `security_logs` | `log_id` | Nullable `actor_user_id` references `users.user_id` with `ON DELETE SET NULL`, preserving audit events after account deletion. |

All financial amounts use `DECIMAL(19,4)`. The UI formats values for display, but the database does not perform currency exchange. Indexes support user/date transaction lookups, budget calculations, goal deadline queries, and ordered security-log reads.

## Relationship notes

- A user can own zero or more transactions, budgets, and financial goals. Each of those rows belongs to exactly one user.
- A security event may have no actor (such as a system event) or one actor. Deleting the actor keeps the event and clears only `actor_user_id`; `actor_email` remains as a historical label.
- `application_settings` has no relationship to user-owned financial data.
- The entity diagram describes the schema currently created by the Java source; `DatabaseManager.java` is the executable schema authority.
