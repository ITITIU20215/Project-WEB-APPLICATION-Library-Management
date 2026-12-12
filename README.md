# Project WEB APPLICATION: Library Management

[![CI](https://github.com/ITITIU20215/Project-WEB-APPLICATION-Library-Management/actions/workflows/ci.yml/badge.svg)](https://github.com/ITITIU20215/Project-WEB-APPLICATION-Library-Management/actions/workflows/ci.yml)

A web application for managing a library, built with a Spring Boot REST API, a React single-page app and a MySQL database.

## Tech stack

| Layer    | Technology                                                        |
| -------- | ----------------------------------------------------------------- |
| Backend  | Java 17, Spring Boot 4.1, Spring Data JPA, Spring Security, Maven |
| Database | MySQL 8.4, Flyway migrations                                      |
| API docs | springdoc-openapi (Swagger UI)                                    |
| Frontend | React 19, Vite 8, Ant Design 6, React Router, Axios, i18next      |
| Tooling  | Docker Compose, ESLint, Prettier, GitHub Actions                  |

## Repository structure

```
.
├── backend/              Spring Boot application (Maven wrapper included)
│   └── src/main/resources/db/migration/   Flyway migrations (db/demo: demo history)
├── frontend/             React + Vite application
├── .github/              CI workflow, issue and PR templates
├── docker-compose.yml    MySQL (+ Adminer) for local development
├── .env.example          Local environment template
└── CONTRIBUTING.md       Git workflow and code style
```

## Prerequisites

- [JDK 17](https://adoptium.net/) (Temurin recommended). Maven is not required; use the wrapper.
- [Node.js LTS](https://nodejs.org/) (includes npm)
- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (on Windows Home, enable WSL 2)
- Git

## Quick start

### 1. Environment

```bash
# bash
cp .env.example .env
# PowerShell
copy .env.example .env
```

The defaults work out of the box, including a development-only `JWT_SECRET` (the backend does not start without one; use a fresh value anywhere else). If port `3307` is already in use on your machine, change `MYSQL_HOST_PORT` in `.env`; the backend picks up the same value.

### 2. Database

```bash
docker compose up -d
```

This starts MySQL on `localhost:3307` (database `library_db`, user `library` / `library`) and Adminer on http://localhost:8081.

Using a native MySQL install instead? Create the database and user, then set `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` in `.env`. Note that XAMPP ships MariaDB, not MySQL.

### 3. Backend

```bash
cd backend
./mvnw spring-boot:run          # bash
.\mvnw.cmd spring-boot:run      # PowerShell
```

Flyway applies migrations on startup.

### Demo accounts and data

The migrations seed these accounts. Every `memberN` account uses `Password@123`.

| Email                       | Password       | Role / use it for                                             |
| --------------------------- | -------------- | ------------------------------------------------------------- |
| `admin@library.local`       | `Admin@123`    | ADMIN (must change password): reports, settings, audit log    |
| `librarian@library.local`   | `Password@123` | LIBRARIAN: the desk, catalog, users, fines, dashboard         |
| `member1@library.local`     | `Password@123` | MEMBER: an overdue loan, a loan due soon, a READY hold        |
| `member2@library.local`     | `Password@123` | MEMBER: active loans, reviews                                 |
| `member3@library.local`     | `Password@123` | MEMBER, deactivated: login is refused                         |
| `member4@library.local`     | `Password@123` | MEMBER: overdue loan and a 40,000 VND unpaid fine             |
| `member5@library.local`     | `Password@123` | MEMBER: 60,000 VND unpaid, over the limit, so borrowing is blocked |
| `member7@library.local`     | `Password@123` | MEMBER: a fine with a part payment                            |

Data:

- `V4` and `V14` (in `db/migration`): 20 books with 3 copies each and the first five accounts.
- `V15__demo_history.sql` (in `db/demo`): 20 more books (2 copies each), `member4` to `member15`, and loans, holds, fines, payments, notifications, reviews and wishlists. Its dates are relative to the day it runs, so overdue loans stay overdue and the READY hold expires 3 days later, like real data.
- The app reads both folders (`spring.flyway.locations` in `application.yml`); the tests read `db/migration` only. To run without the demo history, set `FLYWAY_LOCATIONS=classpath:db/migration` before the first start on an empty database.
- To get fresh demo dates, reset the database: `docker compose down -v`, `docker compose up -d`, then start the backend.

### 4. Frontend

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173, calls the backend on localhost:8080
```

- The dev server proxies `/api` to `http://localhost:8080`, so start the backend first.
- `npm run build` writes the production build to `dist/`.
- To call a backend on another origin, copy `frontend/.env.example` to `frontend/.env` and set `VITE_API_BASE_URL` (origin only, e.g. `http://localhost:8080`).

### URLs

| Service      | URL                                   |
| ------------ | ------------------------------------- |
| Frontend     | http://localhost:5173                 |
| Backend API  | http://localhost:8080/api/v1          |
| Health check | http://localhost:8080/api/v1/health   |
| Swagger UI   | http://localhost:8080/swagger-ui.html |
| Adminer      | http://localhost:8081                 |

## Database schema

The full schema for every feature (F01–F13) already exists. A feature does **not** create its own tables. It adds services, controllers and repository queries on top of the existing entities.

| Migration | Tables                                         | Entities (package `com.library.*`)                   |
| --------- | ---------------------------------------------- | ---------------------------------------------------- |
| V2        | `users` + seeded admin                         | `user.entity.User`, `Role`, `UserStatus`             |
| V3, V4    | `authors`, `publishers`, `categories`, `books`, `book_authors`, `book_categories` + sample books | `catalog.entity.Book`, `Author`, `Publisher`, `Category` |
| V5        | `book_copies`                                  | `inventory.entity.BookCopy`, `CopyStatus`            |
| V6        | search indexes (FULLTEXT on title/subtitle)    | —                                                    |
| V7        | `loans`                                        | `circulation.entity.Loan`, `LoanStatus`              |
| V8        | `reservations`                                 | `reservation.entity.Reservation`, `ReservationStatus` |
| V9        | `fines`, `fine_payments`                       | `fine.entity.Fine`, `FinePayment`, `FineStatus`, `PaymentMethod` |
| V10       | `settings` + default loan rules                | `setting.entity.Setting`, `SettingType`              |
| V11       | `notifications`                                | `notification.entity.Notification`, `NotificationType` |
| V12       | `reviews`, `wishlist_items`                    | `review.entity.Review`, `WishlistItem`               |
| V13       | `audit_logs`                                   | `audit.entity.AuditLog`                              |
| V14       | demo accounts and book copies                  | —                                                    |
| V15 (db/demo) | demo history: books, members, loans, holds, fines | —                                                |

Each feature package also has a basic Spring Data repository (`<feature>/repository`).

Conventions:

- `created_at` / `updated_at` are filled automatically by JPA auditing (UTC). Never call `LocalDate.now()`; inject `LibraryTime` (`com.library.common`):
  - `today()` is the date in the library's time zone (`app.timezone`, default `Asia/Ho_Chi_Minh`). Use it for due dates, overdue checks, fines and hold expiry.
  - `now()` is UTC. Use it for `DATETIME` columns such as `checkout_at`.
  - `startOfDayUtc(day)` converts a library date to the UTC bound for queries on those columns.
  - In unit tests: `new LibraryTime(Clock.fixed(...), ZoneId.of("Asia/Ho_Chi_Minh"))`.
- Enums are stored as text (`@Enumerated(EnumType.STRING)`).
- Relationships are `LAZY`. Map entities to DTOs inside a `@Transactional` service.
- The database enforces these rules on its own. Catch `DataIntegrityViolationException` and return `409` with a specific message. If one is missed, `GlobalExceptionHandler` still returns `409` "The request conflicts with existing data" instead of `500`:
  - unique email, ISBN and barcode
  - at most one `ACTIVE` loan per copy
  - at most one open (`PENDING`/`READY`) hold per member and book
  - at most one fine per loan
  - one review per member and book
- **Schema changes go in a new migration in `db/migration` starting at `V16__...`** (`V15` is the demo history in `db/demo`). Never edit an applied migration.
- `DatabaseSchemaTest` runs all migrations on a real MySQL through Testcontainers and checks that every entity matches the schema. It is skipped when Docker is not running.

## Useful commands

| Task                  | Command                                                 |
| --------------------- | ------------------------------------------------------- |
| Backend tests + build | `./mvnw verify` (PowerShell: `.\mvnw.cmd verify`)       |
| Frontend tests        | `npm test`                                              |
| Frontend lint         | `npm run lint`                                          |
| Frontend format       | `npm run format` / `npm run format:check`               |
| Frontend build        | `npm run build`                                         |
| Stop the database     | `docker compose down` (add `-v` to delete all its data) |

## Troubleshooting

- **`/bin/sh^M: bad interpreter`** when running `./mvnw`: the file was checked out with CRLF line endings. Delete `backend/mvnw` and restore it with `git checkout -- backend/mvnw`; `.gitattributes` makes Git write it with LF.
- **Backend fails with "JWT_SECRET (app.jwt.secret) must be at least 32 bytes":** your `.env` is older than the login feature. Copy the `JWT_SECRET` line from `.env.example` into `.env`.
- **Port 3307 already in use:** set another `MYSQL_HOST_PORT` in `.env`, then `docker compose up -d` again.
- **`npm run dev` shows network errors:** start the backend and check http://localhost:8080/api/v1/health.
- **Flyway checksum mismatch:** an applied migration was edited. Revert the edit and add a new migration instead.

## Team setup

1. Add teammates under **Settings → Collaborators**.
2. Under **Settings → Branches → main**, raise **Required approvals** to 1.

See [CONTRIBUTING.md](CONTRIBUTING.md) for the branch, commit and pull request workflow.
