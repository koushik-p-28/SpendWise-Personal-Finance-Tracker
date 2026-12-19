<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="frontend/public/logo-dark.png">
  <source media="(prefers-color-scheme: light)" srcset="frontend/public/logo-light.png">
  <img alt="SpendWise Logo" src="frontend/public/logo-light.png" width="120">
</picture>

# SpendWise

### Your Personal Finance Command Center

<!-- TODO: Replace placeholders below once frontend and backend are deployed -->
![Live Demo](https://img.shields.io/badge/🌐_Live_Demo-TODO:_Add_Deployed_URL-lightgrey?style=for-the-badge)
![API Status](https://img.shields.io/badge/⚡_API_Status-TODO:_Add_Deployed_URL-lightgrey?style=for-the-badge)
[![GitHub](https://img.shields.io/badge/📦_Source-GitHub-181717?style=for-the-badge&logo=github)](https://github.com/koushik-p-28/SpendWise-Personal-Finance-Tracker)

*A full-stack personal finance tracker for tracking expenses, managing budgets, and visualizing spending patterns — built with React, Java 21, Spring Boot, and MySQL 8.*

</div>

---

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                       CLIENT TIER                           │
│           React 19 • Vite • Tailwind CSS v4 (JS)            │
│         Recharts • Framer Motion • Axios • Lucide           │
└──────────────────────────┬──────────────────────────────────┘
                           │  HTTP / REST (JSON) on :8000
                           │  Authorization: Bearer <JWT>
┌──────────────────────────┴──────────────────────────────────┐
│                     APPLICATION TIER                        │
│        Java 21 • Spring Boot 3.3.5 • Spring Security        │
│         Spring Data JPA • Flyway • JWT HS256 (jjwt)         │
└──────────────────────────┬──────────────────────────────────┘
                           │  JDBC / HikariCP (TCP 3306)
┌──────────────────────────┴──────────────────────────────────┐
│                        DATA TIER                            │
│                          MySQL 8                            │
│   users • accounts • categories • transactions • budgets    │
│                          alerts                             │
└─────────────────────────────────────────────────────────────┘
```

---

## Tech Stack

| Layer | Technologies |
|---|---|
| **Frontend** | React 19, Vite, Tailwind CSS v4, Recharts, Framer Motion, Axios, Lucide React (JavaScript/JSX) |
| **Backend** | Java 21, Spring Boot 3.3.5, Spring Web, Spring Data JPA, Spring Security, Bean Validation |
| **Database** | MySQL 8, Flyway Migrations (`V1` schema + `V2` system categories seed) |
| **Auth** | Stateless JWT (HS256, 24h expiry), BCrypt password hashing |
| **Testing** | JUnit 5 + MockMvc (MySQL 8), Vitest + Testing Library, ESLint |
| **Container / CI** | Multi-stage non-root Docker image (`eclipse-temurin:21-jre-alpine`), GitHub Actions |

---

## Project Structure

```
SpendWise-Personal-Finance-Tracker/
├── backend-spring/
│   ├── src/main/java/com/spendwise/
│   │   ├── config/          # CORS, JWT properties, Spring Security
│   │   ├── controller/      # REST controllers (/auth, /accounts, /categories, /transactions, /budgets, /dashboard)
│   │   ├── dto/             # Java record request/response DTOs
│   │   ├── entity/          # JPA entities (DECIMAL(15,2) / BigDecimal, UTC Instants)
│   │   ├── exception/       # GlobalExceptionHandler -> {"detail": "<string>"}
│   │   ├── repository/      # Spring Data JPA repositories & aggregations
│   │   ├── security/        # JwtService + JwtAuthFilter
│   │   ├── service/         # Transactional business logic & alert evaluation
│   │   └── spec/            # JPA Specifications for transaction filtering
│   ├── src/main/resources/
│   │   ├── db/migration/    # Flyway V1 (schema) & V2 (system categories seed)
│   │   ├── application.yml  # Base/prod config (PORT:8000, clean-disabled: true, no JWT_SECRET default)
│   │   └── application-local.yml # Local profile enabling allowPublicKeyRetrieval=true
│   ├── src/test/            # Boot + full integration tests (guarded to *_test DBs)
│   ├── .env.example
│   ├── Dockerfile
│   └── pom.xml
├── frontend/                # React 19 + Vite client (plain JS/JSX)
├── docs/
│   ├── API_CONTRACT.md      # Full REST API specification
│   └── SCHEMA.md            # MySQL schema & index reference
└── .github/workflows/ci.yml # Backend (Java 21 + MySQL 8) & Frontend (Node 20) CI
```

---

## Quick Start

### Prerequisites

- **Java 21** (JDK 21) & **Maven 3.9+**
- **MySQL 8.0**
- **Node.js ≥ 20** & **npm**

### 1. Database Setup

Create the application and test databases in MySQL 8:

```sql
CREATE DATABASE IF NOT EXISTS spendwise CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS spendwise_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Flyway runs `V1__create_tables.sql` and `V2__seed_system_categories.sql` automatically at startup.

### 2. Backend Setup (`backend-spring/`)

> **Note:** `backend-spring/.env.example` is a reference template — Spring Boot does not auto-load `.env` files unless sourced into your shell or configured in your IDE.

Required and key environment variables:
- `JWT_SECRET` (**required**, at least 32 characters/bytes for HS256 — the application refuses to start if unset, blank, or shorter than 32 bytes).
- `SPRING_PROFILES_ACTIVE=local` (activates `application-local.yml`, whose default `DB_URL` adds `allowPublicKeyRetrieval=true` for unencrypted local MySQL 8 without SSL).
- `DB_USER` (defaults to `root`) and `DB_PASSWORD` (defaults to empty).
- `DB_URL` (optional; omit it when using `SPRING_PROFILES_ACTIVE=local` with local `spendwise`, or include `&allowPublicKeyRetrieval=true` if overriding for unencrypted local MySQL 8).
- `PORT` (defaults to **`8000`**, matching the frontend's default `http://localhost:8000` with no frontend edits required).

**Linux / macOS (bash):**
```bash
cd backend-spring
cp .env.example .env   # optional reference; export variables into your shell below
export SPRING_PROFILES_ACTIVE="local"
export JWT_SECRET="replace-with-a-secure-random-secret-at-least-32-chars"
export DB_USER="root"
export DB_PASSWORD="your-mysql-password"

mvn spring-boot:run
```

**Windows (PowerShell):**
```powershell
cd backend-spring
$env:SPRING_PROFILES_ACTIVE = "local"
$env:JWT_SECRET = "replace-with-a-secure-random-secret-at-least-32-chars"
$env:DB_USER = "root"
$env:DB_PASSWORD = "your-mysql-password"

mvn spring-boot:run
```

Once started, verify the backend at `http://localhost:8000/` (expects `{"status":"ok","app":"SpendWise API"}`).

> **Note:** Production `application.yml` omits `allowPublicKeyRetrieval=true` and keeps `spring.flyway.clean-disabled: true`. Use `SPRING_PROFILES_ACTIVE=local` only for local MySQL 8 connections without TLS.

### 3. Frontend Setup (`frontend/`)

```bash
cd frontend
npm install
npm run dev
```

Frontend runs at `http://localhost:5173` and connects to `http://localhost:8000` by default (override with `VITE_API_URL` if needed).

### Run locally on Windows

1. In one PowerShell window (from the repository root), run the backend helper script (prompts securely for your MySQL `root` password, generates a session `JWT_SECRET`, and auto-creates `spendwise` if needed):
   ```powershell
   .\scripts\run-backend-local.ps1
   ```
2. In a second PowerShell window, start the frontend dev server (run `npm install` once first if dependencies are not installed):
   ```powershell
   cd frontend
   npm run dev
   ```
3. Open `http://localhost:5173` in your browser.

---

## Testing

### Backend (requires MySQL 8 & `spendwise_test` database)

Tests read `TEST_DB_URL`, `TEST_DB_USER`, and `TEST_DB_PASSWORD` (defaulting to `jdbc:mysql://localhost:3306/spendwise_test` / `root` / empty password). A `TestDatabaseGuard` fails fast if the database name does not end with `_test`.

```bash
# Linux / macOS (bash)
cd backend-spring
TEST_DB_USER=root TEST_DB_PASSWORD=your-mysql-password mvn verify
```

```powershell
# Windows (PowerShell)
cd backend-spring
$env:TEST_DB_USER = "root"
$env:TEST_DB_PASSWORD = "your-mysql-password"
mvn verify
```

### Frontend

```bash
cd frontend
npm run lint
npm test
npm run build
```

---

## Docker (Backend)

```bash
cd backend-spring
docker build -t spendwise-backend .
docker run -p 8000:8000 \
  -e PORT=8000 \
  -e JWT_SECRET="replace-with-a-secure-random-secret-at-least-32-chars" \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/spendwise?serverTimezone=UTC&characterEncoding=UTF-8&useSSL=false" \
  -e DB_USER="root" \
  -e DB_PASSWORD="your-mysql-password" \
  spendwise-backend
```

---

## API Endpoints Summary

See [docs/API_CONTRACT.md](docs/API_CONTRACT.md) and [docs/SCHEMA.md](docs/SCHEMA.md) for the complete request/response schemas and error contracts.

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/` | Health probe (`{"status":"ok","app":"SpendWise API"}`) |
| `POST` | `/auth/register` | Register user & return JWT |
| `POST` | `/auth/login` | Authenticate user & return JWT |
| `GET` | `/auth/me` | Current user profile |
| `GET` / `POST` | `/accounts/` | List / create accounts (`bank\|cash\|credit\|upi`) |
| `PUT` / `DELETE` | `/accounts/{id}` | Update / delete account (`409` if transactions exist) |
| `GET` / `POST` | `/categories/` | List system + custom categories / create custom category |
| `PUT` / `DELETE` | `/categories/{id}` | Update / delete own custom category |
| `GET` / `POST` | `/transactions/` | Filter / create transactions (atomic balance + alert updates) |
| `PUT` / `DELETE` | `/transactions/{id}` | Update / delete transaction (recalculates balances) |
| `GET` | `/transactions/export` | Export filtered transactions as CSV |
| `GET` / `POST` | `/budgets/` | List / create monthly category budgets (auto-creates 90% alert) |
| `GET` | `/budgets/status` | Monthly spend vs. limit breakdown |
| `PUT` / `DELETE` | `/budgets/{id}` | Update / delete budget |
| `GET` | `/dashboard/summary` | Monthly totals & active triggered alerts count |
| `GET` | `/dashboard/by-category` | Monthly expense totals grouped by category |
| `GET` | `/dashboard/over-time` | Daily expense totals over trailing N days |
