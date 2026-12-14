-- ============================================================
--  V1 — Create all tables
--  Charset: utf8mb4 / utf8mb4_unicode_ci throughout (emoji safe)
--  All FKs use RESTRICT on delete/update except alerts→budgets (CASCADE)
-- ============================================================

-- ── users ────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    name          VARCHAR(255) NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ── accounts ─────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS accounts (
    id         BIGINT                              NOT NULL AUTO_INCREMENT,
    user_id    BIGINT                              NOT NULL,
    name       VARCHAR(255)                        NOT NULL,
    type       ENUM('bank','cash','credit','upi')  NOT NULL,
    balance    DECIMAL(15, 2)                      NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP                           NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_accounts_user_id (user_id),
    CONSTRAINT fk_accounts_user
        FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ── categories ───────────────────────────────────────────────
--  user_id IS NULL  → system category (shared, read-only for all users)
--  user_id NOT NULL → user-owned custom category
CREATE TABLE IF NOT EXISTS categories (
    id      BIGINT       NOT NULL AUTO_INCREMENT,
    user_id BIGINT           NULL,
    name    VARCHAR(255) NOT NULL,
    icon    VARCHAR(50)  NOT NULL DEFAULT '📁',
    color   VARCHAR(20)  NOT NULL DEFAULT '#737373',
    PRIMARY KEY (id),
    KEY idx_categories_user_id (user_id),
    CONSTRAINT fk_categories_user
        FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ── transactions ─────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS transactions (
    id          BIGINT                       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT                       NOT NULL,
    account_id  BIGINT                       NOT NULL,
    category_id BIGINT                       NOT NULL,
    amount      DECIMAL(15, 2)               NOT NULL,
    type        ENUM('income','expense')     NOT NULL,
    description VARCHAR(1000)               NOT NULL DEFAULT '',
    date        TIMESTAMP                    NOT NULL,
    created_at  TIMESTAMP                    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    -- Composite index covers filtered list + budget-spend queries
    KEY idx_transactions_user_date     (user_id, date),
    KEY idx_transactions_user_category (user_id, category_id),
    KEY idx_transactions_account_id    (account_id),
    CONSTRAINT fk_transactions_user
        FOREIGN KEY (user_id)     REFERENCES users      (id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_account
        FOREIGN KEY (account_id)  REFERENCES accounts   (id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_category
        FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ── budgets ──────────────────────────────────────────────────
--  UNIQUE (user_id, category_id, month, year) — one budget per category per month
CREATE TABLE IF NOT EXISTS budgets (
    id           BIGINT         NOT NULL AUTO_INCREMENT,
    user_id      BIGINT         NOT NULL,
    category_id  BIGINT         NOT NULL,
    month        TINYINT        NOT NULL,   -- 1-12
    year         SMALLINT       NOT NULL,   -- e.g. 2024
    limit_amount DECIMAL(15, 2) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_budgets_user_category_month_year (user_id, category_id, month, year),
    CONSTRAINT fk_budgets_user
        FOREIGN KEY (user_id)     REFERENCES users      (id) ON DELETE RESTRICT,
    CONSTRAINT fk_budgets_category
        FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ── alerts ───────────────────────────────────────────────────
--  triggered_at is set once (never reset) when spend >= threshold % of limit.
--  ON DELETE CASCADE: deleting a budget auto-removes its alerts.
CREATE TABLE IF NOT EXISTS alerts (
    id            BIGINT    NOT NULL AUTO_INCREMENT,
    user_id       BIGINT    NOT NULL,  -- denormalised for fast dashboard count
    budget_id     BIGINT    NOT NULL,
    threshold_pct INT       NOT NULL DEFAULT 90,
    triggered_at  TIMESTAMP     NULL,  -- NULL = not yet triggered
    PRIMARY KEY (id),
    KEY idx_alerts_user_id   (user_id),
    KEY idx_alerts_budget_id (budget_id),
    CONSTRAINT fk_alerts_user
        FOREIGN KEY (user_id)   REFERENCES users   (id) ON DELETE RESTRICT,
    CONSTRAINT fk_alerts_budget
        FOREIGN KEY (budget_id) REFERENCES budgets (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
