# SpendWise Database Schema (MySQL 8 / Spring Data JPA)

> Migrating from MongoDB to MySQL 8 with a fully normalized relational schema.  
> All monetary values use `DECIMAL(15,2)` / `BigDecimal` — never `float` or `double`.  
> All timestamps stored in UTC (`TIMESTAMP` columns with `DEFAULT CURRENT_TIMESTAMP`).  
> Primary keys: `BIGINT AUTO_INCREMENT`.  
> Foreign keys enforced with `RESTRICT` on delete/update unless noted.

---

## Tables Overview

```
users
accounts      → FK → users
categories    → FK → users (nullable — NULL = system category)
transactions  → FK → users, accounts, categories
budgets       → FK → users, categories
alerts        → FK → users, budgets
```

---

## Table: `users`

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | |
| `email` | VARCHAR(255) | NOT NULL, UNIQUE | |
| `password_hash` | VARCHAR(255) | NOT NULL | BCrypt hash |
| `name` | VARCHAR(255) | NOT NULL | min length 1 |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | UTC |

**Indexes**: PRIMARY KEY (`id`), UNIQUE (`email`)

---

## Table: `accounts`

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | |
| `user_id` | BIGINT | NOT NULL, FK → users(id) RESTRICT | |
| `name` | VARCHAR(255) | NOT NULL | |
| `type` | ENUM('bank','cash','credit','upi') | NOT NULL | |
| `balance` | DECIMAL(15,2) | NOT NULL, DEFAULT 0.00 | adjusted by transactions |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | UTC |

**Indexes**: PRIMARY KEY (`id`), INDEX `idx_accounts_user_id` (`user_id`)

**FK constraints**: `user_id` → `users(id)` ON DELETE RESTRICT ON UPDATE CASCADE

---

## Table: `categories`

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | |
| `user_id` | BIGINT | NULLABLE, FK → users(id) RESTRICT | NULL = system category |
| `name` | VARCHAR(255) | NOT NULL | |
| `icon` | VARCHAR(50) | NOT NULL, DEFAULT '📁' | emoji string |
| `color` | VARCHAR(20) | NOT NULL, DEFAULT '#737373' | hex color |

**Indexes**: PRIMARY KEY (`id`), INDEX `idx_categories_user_id` (`user_id`)

**FK constraints**: `user_id` → `users(id)` ON DELETE RESTRICT ON UPDATE CASCADE (nullable)

### System Category Seed Data (Flyway migration V2)

```sql
INSERT INTO categories (user_id, name, icon, color) VALUES
  (NULL, 'Food & Dining',    '🍔', '#525252'),
  (NULL, 'Transportation',   '🚗', '#5e5e5e'),
  (NULL, 'Shopping',         '🛍️', '#6b6b6b'),
  (NULL, 'Entertainment',    '🎬', '#787878'),
  (NULL, 'Bills & Utilities','💡', '#858585'),
  (NULL, 'Health',           '🏥', '#929292'),
  (NULL, 'Education',        '📚', '#9e9e9e'),
  (NULL, 'Salary',           '💰', '#ababab'),
  (NULL, 'Freelance',        '💻', '#b8b8b8'),
  (NULL, 'Other',            '📦', '#c4c4c4');
```

> Do **not** seed on user register. Seed once via Flyway V2 migration.

---

## Table: `transactions`

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | |
| `user_id` | BIGINT | NOT NULL, FK → users(id) RESTRICT | |
| `account_id` | BIGINT | NOT NULL, FK → accounts(id) RESTRICT | |
| `category_id` | BIGINT | NOT NULL, FK → categories(id) RESTRICT | |
| `amount` | DECIMAL(15,2) | NOT NULL | must be > 0 |
| `type` | ENUM('income','expense') | NOT NULL | |
| `description` | VARCHAR(1000) | NOT NULL, DEFAULT '' | |
| `date` | TIMESTAMP | NOT NULL | the logical transaction date |
| `created_at` | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | UTC |

**Indexes**:
- PRIMARY KEY (`id`)
- INDEX `idx_transactions_user_date` (`user_id`, `date`) — covers list/filter queries
- INDEX `idx_transactions_user_category` (`user_id`, `category_id`) — covers budget spend queries
- INDEX `idx_transactions_account_id` (`account_id`)

**FK constraints**:
- `user_id` → `users(id)` ON DELETE RESTRICT
- `account_id` → `accounts(id)` ON DELETE RESTRICT
- `category_id` → `categories(id)` ON DELETE RESTRICT

---

## Table: `budgets`

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | |
| `user_id` | BIGINT | NOT NULL, FK → users(id) RESTRICT | |
| `category_id` | BIGINT | NOT NULL, FK → categories(id) RESTRICT | |
| `month` | TINYINT | NOT NULL | 1–12 |
| `year` | SMALLINT | NOT NULL | ≥ 2000 |
| `limit_amount` | DECIMAL(15,2) | NOT NULL | must be > 0 |

**Indexes**:
- PRIMARY KEY (`id`)
- UNIQUE `uk_budgets_user_category_month_year` (`user_id`, `category_id`, `month`, `year`) — enforces "one budget per category per month" at DB level

**FK constraints**:
- `user_id` → `users(id)` ON DELETE RESTRICT
- `category_id` → `categories(id)` ON DELETE RESTRICT

---

## Table: `alerts`

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | |
| `user_id` | BIGINT | NOT NULL, FK → users(id) RESTRICT | denormalized for fast query |
| `budget_id` | BIGINT | NOT NULL, FK → budgets(id) CASCADE | cascade-delete with budget |
| `threshold_pct` | INT | NOT NULL, DEFAULT 90 | 1–100 |
| `triggered_at` | TIMESTAMP | NULLABLE | set when spend ≥ threshold%; **never reset** |

**Indexes**:
- PRIMARY KEY (`id`)
- INDEX `idx_alerts_user_id` (`user_id`)
- INDEX `idx_alerts_budget_id` (`budget_id`)

**FK constraints**:
- `user_id` → `users(id)` ON DELETE RESTRICT
- `budget_id` → `budgets(id)` ON DELETE CASCADE — when a budget is deleted, its alerts are deleted too

> **Alert lifecycle**:
> 1. Created automatically when a budget is created: `threshold_pct=90, triggered_at=NULL`.
> 2. `triggered_at` is set (once) when any expense transaction causes total monthly spend for that category ≥ `limit_amount * threshold_pct / 100`.
> 3. `triggered_at` is **never cleared** — not even if transactions are deleted.
> 4. `dashboard/summary.active_alerts` = `COUNT(*) FROM alerts WHERE user_id = ? AND triggered_at IS NOT NULL`.

---

## Flyway Migration Plan

| Version | Description |
|---|---|
| V1 | Create tables: users, accounts, categories, transactions, budgets, alerts |
| V2 | Seed 10 system categories (user_id = NULL) |

File names: `V1__create_tables.sql`, `V2__seed_system_categories.sql`

---

## Entity Relationship Diagram

```
users (1) ──< accounts (many)
users (1) ──< categories (many, nullable user_id)
users (1) ──< transactions (many)
users (1) ──< budgets (many)
users (1) ──< alerts (many)

accounts  (1) ──< transactions (many)  [RESTRICT on delete]
categories(1) ──< transactions (many)  [RESTRICT on delete]
categories(1) ──< budgets (many)       [RESTRICT on delete]
budgets   (1) ──< alerts (many)        [CASCADE on delete]
```

---

## Money Handling Rules

1. Always use `DECIMAL(15,2)` in MySQL and `BigDecimal` in Java.
2. Never cast to `float` or `double` at any point.
3. Round to 2 decimal places before storing and after arithmetic.
4. Balance updates: `account.balance = account.balance + delta` where delta is `+amount` (income) or `-amount` (expense).
5. Balance reversal on delete: apply the opposite delta.
6. Balance transfer on account change in PUT transaction: reverse old account, apply to new account.

---

## Query Patterns (no N+1)

### Budget Status (single query per call, not per budget)
```sql
SELECT b.id, b.category_id, c.name, c.color, c.icon,
       b.month, b.year, b.limit_amount,
       COALESCE(SUM(CASE WHEN t.type = 'expense' 
                         AND MONTH(t.date) = b.month 
                         AND YEAR(t.date) = b.year 
                    THEN t.amount ELSE 0 END), 0) AS spent_amount
FROM budgets b
JOIN categories c ON c.id = b.category_id
LEFT JOIN transactions t ON t.category_id = b.category_id 
    AND t.user_id = b.user_id
    AND t.type = 'expense'
    AND MONTH(t.date) = b.month AND YEAR(t.date) = b.year
WHERE b.user_id = ?
  AND b.month = ? AND b.year = ?
GROUP BY b.id, b.category_id, c.name, c.color, c.icon, b.month, b.year, b.limit_amount
```

### Dashboard By-Category (single query)
```sql
SELECT t.category_id, c.name, c.color, c.icon,
       SUM(t.amount) AS amount
FROM transactions t
JOIN categories c ON c.id = t.category_id
WHERE t.user_id = ?
  AND t.type = 'expense'
  AND t.date >= ? AND t.date < ?
GROUP BY t.category_id, c.name, c.color, c.icon
ORDER BY amount DESC
```
