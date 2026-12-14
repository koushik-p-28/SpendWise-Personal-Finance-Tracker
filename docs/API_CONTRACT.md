# SpendWise API Contract

> **Source of truth**: `backend/app/routers/*.py` (not the README).  
> All paths accept trailing-slash and non-trailing-slash variants.  
> All IDs are **strings** in JSON responses.  
> Timestamps: **ISO-8601 UTC** strings (`created_at`) or full ISO-8601 (`date` field on transactions).  
> Money: represented as a JSON `number` (always rounded to 2 decimal places).  
> Every error body is exactly `{"detail": "<string>"}`. Validation failures → 422 with one joined string.

---

## Global

| Item | Value |
|---|---|
| Base URL | `http://localhost:8000` (`${PORT:8000}`, matches frontend default) |
| Auth scheme | Bearer token in `Authorization` header |
| Content-Type | `application/json` |
| CORS origins | `ALLOWED_ORIGINS` env var (comma-separated). `*` allowed without credentials. |

### Health

```
GET /
Response 200: {"status": "ok", "app": "SpendWise API"}
```

---

## Auth — `/auth`

### POST `/auth/register` → 201

**Request body**
```json
{
  "email": "string (valid email)",
  "password": "string (min 6 chars)",
  "name": "string (min 1 char)"
}
```

**Response 201**
```json
{
  "access_token": "string",
  "token_type": "bearer",
  "user": {
    "id": "string",
    "email": "string",
    "name": "string",
    "created_at": "ISO-8601 UTC timestamp"
  }
}
```

**Errors**
- `400 {"detail": "Email already registered"}` — duplicate email

### POST `/auth/login` → 200

**Request body**
```json
{"email": "string", "password": "string"}
```

**Response 200** — same shape as register response (`access_token`, `token_type`, `user`).

**Errors**
- `401 {"detail": "Invalid email or password"}` — no user or wrong password

### GET `/auth/me` → 200

Requires Bearer token.

**Response 200**
```json
{"id": "string", "email": "string", "name": "string", "created_at": "ISO-8601 UTC timestamp"}
```

**Errors**
- `401 {"detail": "Invalid or expired token"}` — missing/invalid/expired JWT
- `401 {"detail": "Invalid token payload"}` — JWT has no `sub` claim
- `401 {"detail": "User not found"}` — user deleted after token issued

> **JWT spec**: HS256, 24 h expiry, `sub` = user id (string).  
> App MUST refuse to start if `JWT_SECRET` env var is missing (no fallback default).

---

## Accounts — `/accounts`

All endpoints require Bearer token. All responses include `id`, `user_id` as strings.

### GET `/accounts/` → 200

Returns list of user's accounts sorted by insertion order (no explicit sort in original).

**Response item**
```json
{
  "id": "string",
  "user_id": "string",
  "name": "string",
  "type": "bank|cash|credit|upi",
  "balance": 1000.50,
  "created_at": "ISO-8601 UTC string"
}
```

### POST `/accounts/` → 201

**Request body**
```json
{
  "name": "string (min 1)",
  "type": "bank|cash|credit|upi",
  "balance": 0.0
}
```

**Response 201** — AccountResponse (same as GET item)

### PUT `/accounts/{id}` → 200

Partial update — null/absent fields unchanged.

**Request body** — same fields as POST, all optional.

**Response 200** — AccountResponse

**Errors**
- `404 {"detail": "Account not found"}` — not found or belongs to another user
- `409 {"detail": "..."}` — FK constraint (transactions exist); **fixed bug** — original deleted silently

### DELETE `/accounts/{id}` → 204

**Errors**
- `404 {"detail": "Account not found"}`
- `409 {"detail": "Cannot delete account with existing transactions"}` — **new behavior** required by spec (FK RESTRICT)

---

## Categories — `/categories`

### GET `/categories/` → 200

Returns system categories (user_id = null) **plus** caller's custom categories.

**Response item**
```json
{
  "id": "string",
  "user_id": "string | null",
  "name": "string",
  "icon": "string (emoji)",
  "color": "string (hex color)"
}
```

### POST `/categories/` → 201

Creates a custom category for the authenticated user.

**Request body**
```json
{"name": "string (min 1)", "icon": "📁", "color": "#6366f1"}
```

### PUT `/categories/{id}` → 200

Own custom categories only. Partial update.

**Errors**
- `404 {"detail": "Category not found"}`
- `403 {"detail": "Cannot edit system categories"}` — when user_id is null
- `403 {"detail": "Cannot edit this category"}` — belongs to another user

### DELETE `/categories/{id}` → 204

Own custom categories only.

**Errors**
- `404 {"detail": "Category not found"}`
- `403 {"detail": "Cannot delete system categories"}`
- `403 {"detail": "Cannot delete this category"}` — belongs to another user
- `409 {"detail": "..."}` — FK RESTRICT (transactions reference this category)

> **System categories** are seeded via Flyway migration (NOT on register). The 10 system categories:
> Food & Dining 🍔 #525252, Transportation 🚗 #5e5e5e, Shopping 🛍️ #6b6b6b, Entertainment 🎬 #787878, Bills & Utilities 💡 #858585, Health 🏥 #929292, Education 📚 #9e9e9e, Salary 💰 #ababab, Freelance 💻 #b8b8b8, Other 📦 #c4c4c4

---

## Transactions — `/transactions`

### GET `/transactions/` → 200

**Query params** (all optional):
- `start_date` — ISO-8601 string; filters `date >= start_date`
- `end_date` — ISO-8601 string; filters `date <= end_date`
- `category_id` — string ID
- `type` — `income|expense`
- `account_id` — string ID

Results sorted by `date` DESC, max 500 rows.

**Response item**
```json
{
  "id": "string",
  "user_id": "string",
  "account_id": "string",
  "category_id": "string",
  "amount": 500.00,
  "type": "income|expense",
  "description": "string",
  "date": "ISO-8601 full datetime string",
  "created_at": "ISO-8601 full datetime string"
}
```

> **Date parsing note**: The frontend does `new Date(txn.date).toLocaleDateString()` and `new Date(initialData.date).toISOString().slice(0, 16)`. The backend must emit `date` as a **full ISO-8601 datetime string** (e.g. `"2023-10-01T00:00:00Z"`) so that `new Date(...)` parses correctly in all browsers.

### POST `/transactions/` → 201

**Request body**
```json
{
  "account_id": "string",
  "category_id": "string",
  "amount": 500.00,
  "type": "income|expense",
  "description": "",
  "date": "ISO-8601 datetime"
}
```

**Validation**: `amount > 0`; account must belong to the authenticated user.

**Side effects**:
1. `account.balance += amount` if income; `-= amount` if expense (atomic with transaction insert — one `@Transactional`).
2. If `type == "expense"`: run budget-alert check for the category+month+year.

**Errors**
- `404 {"detail": "Account not found"}` — account not found or belongs to another user

### PUT `/transactions/{id}` → 200

**Partial update** — null/absent fields unchanged.

**Request body** — same fields as POST, all optional.

**Fixed bugs**:
1. Verify new `account_id` belongs to authenticated user (security hole in original).
2. Verify new `category_id` belongs to authenticated user or is a system category.
3. Moving to a different account: reverse balance effect on old account, apply on new account.
4. Changing amount/type/date/category: re-run alert check on resulting category+month.

**Errors**
- `404 {"detail": "Transaction not found"}`
- `404 {"detail": "Account not found"}` — new account_id invalid/unauthorized

### DELETE `/transactions/{id}` → 204

Reverses the balance effect on the associated account (atomic with delete).

**Errors**
- `404 {"detail": "Transaction not found"}`

### GET `/transactions/export` → 200

CSV export, max 5000 rows, sorted by date DESC.

**Query params**: `start_date`, `end_date` (same semantics as list).

**Response headers**:
```
Content-Type: text/csv
Content-Disposition: attachment; filename=transactions.csv
```

**CSV columns**: `Date,Type,Category,Account,Amount,Description`

---

## Budgets — `/budgets`

### GET `/budgets/status` → 200

**Query params**: `month` (int 1–12), `year` (int ≥ 2000). Default = current UTC month/year.

**Response** — list of BudgetStatus objects:
```json
[
  {
    "id": "string",
    "category_id": "string",
    "category_name": "string",
    "category_color": "string",
    "category_icon": "string",
    "month": 10,
    "year": 2023,
    "limit_amount": 200.00,
    "spent_amount": 100.00,
    "percentage": 50.0,
    "exceeded": false
  }
]
```

- `percentage` = `round((spent / limit) * 100, 1)` — 1 decimal place.
- `exceeded` = `percentage >= 100`.
- `spent_amount` = sum of all expenses for this user + category + month (single JOIN+GROUP BY query — no N+1).

### GET `/budgets/` → 200

**Query params**: `month`, `year` (optional). If **neither** is given, defaults to current UTC month+year. If only one is given, filters by that one only.

**Response item**
```json
{
  "id": "string",
  "user_id": "string",
  "category_id": "string",
  "month": 10,
  "year": 2023,
  "limit_amount": 200.00
}
```

### POST `/budgets/` → 201

**Request body**
```json
{
  "category_id": "string",
  "month": 10,
  "year": 2023,
  "limit_amount": 200.00
}
```

**Side effect**: auto-creates an alert record with `threshold_pct = 90`, `triggered_at = null`.

**Errors**
- `400 {"detail": "Budget already exists for this category and month"}`

### PUT `/budgets/{id}` → 200

Partial update. Must belong to authenticated user.

**Errors**
- `404 {"detail": "Budget not found"}`

### DELETE `/budgets/{id}` → 204

Also deletes associated alerts.

**Errors**
- `404 {"detail": "Budget not found"}`

---

## Dashboard — `/dashboard`

### GET `/dashboard/summary` → 200

**Query params**: `month`, `year` (optional, default = current UTC).

**Response**
```json
{
  "month": 10,
  "year": 2023,
  "total_income": 500.00,
  "total_expense": 190.00,
  "net_balance": 310.00,
  "active_alerts": 1
}
```

- `active_alerts` = count of alert records where `triggered_at IS NOT NULL` (for the authenticated user, **all time** — not filtered by month).

> **Important**: alerts never reset once triggered. `active_alerts` counts all alerts that were ever triggered for this user.

### GET `/dashboard/by-category` → 200

**Query params**: `month`, `year` (optional, default = current UTC).

Returns expense totals per category, sorted by `amount` DESC. Uses single JOIN+GROUP BY (no N+1).

**Response**
```json
[
  {
    "category_id": "string",
    "category_name": "string",
    "category_color": "string",
    "category_icon": "string",
    "amount": 190.00
  }
]
```

### GET `/dashboard/over-time` → 200

**Query params**: `days` (int, default 30).

Returns daily expense totals for the last N days, sorted by `date` ASC.

**Response**
```json
[{"date": "YYYY-MM-DD", "amount": 100.00}]
```

---

## Alert Semantics

- An alert is created automatically when a budget is created (`threshold_pct = 90`, `triggered_at = null`).
- `triggered_at` is set to the current UTC timestamp the first time `spent >= limit * threshold_pct / 100`.
- Once set, `triggered_at` is **never reset** (even if transactions are deleted and spend drops below threshold).
- `dashboard/summary.active_alerts` = count of this user's alerts with `triggered_at IS NOT NULL`.

---

## Validation Error Format

All Bean Validation failures return:
```
HTTP 422
{"detail": "<joined string of all violation messages>"}
```

Never an array, never a nested object.

---

## Ownership & Security Rules

1. All resource reads/writes are scoped to the authenticated user.
2. PUT `/transactions/{id}` — verify **new** `account_id` belongs to authenticated user (original bug: not verified).
3. PUT `/transactions/{id}` — verify **new** `category_id` belongs to authenticated user or is a system category.
4. Deleting account/category that has transactions → FK RESTRICT → 409.

---

## DTOs (Java records, Spring Boot)

### Auth
```
UserRegisterRequest(String email, String password, String name)
UserLoginRequest(String email, String password)
UserResponse(String id, String email, String name, String created_at)
AuthResponse(String access_token, String token_type, UserResponse user)
```

### Account
```
AccountCreateRequest(String name, String type, BigDecimal balance)
AccountUpdateRequest(String name, String type, BigDecimal balance)   // all Optional
AccountResponse(String id, String user_id, String name, String type, BigDecimal balance, String created_at)
```

### Category
```
CategoryCreateRequest(String name, String icon, String color)
CategoryUpdateRequest(String name, String icon, String color)        // all Optional
CategoryResponse(String id, String user_id, String name, String icon, String color)
```

### Transaction
```
TransactionCreateRequest(String account_id, String category_id, BigDecimal amount, String type, String description, String date)
TransactionUpdateRequest(...)                                        // all Optional
TransactionResponse(String id, String user_id, String account_id, String category_id, BigDecimal amount, String type, String description, String date, String created_at)
```

### Budget
```
BudgetCreateRequest(String category_id, int month, int year, BigDecimal limit_amount)
BudgetUpdateRequest(...)                                             // all Optional
BudgetResponse(String id, String user_id, String category_id, int month, int year, BigDecimal limit_amount)
BudgetStatusResponse(String id, String category_id, String category_name, String category_color, String category_icon, int month, int year, BigDecimal limit_amount, BigDecimal spent_amount, BigDecimal percentage, boolean exceeded)
```

### Dashboard
```
DashboardSummaryResponse(int month, int year, BigDecimal total_income, BigDecimal total_expense, BigDecimal net_balance, long active_alerts)
SpendingByCategoryItem(String category_id, String category_name, String category_color, String category_icon, BigDecimal amount)
SpendingOverTimeItem(String date, BigDecimal amount)
```
