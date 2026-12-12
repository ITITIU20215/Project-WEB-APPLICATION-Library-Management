# Contributing

## Workflow

1. Open a **Feature** or **Bug** issue (use the templates). Feature issues carry a feature ID such as `F06`.
2. Create a branch from `main`:
   - `feat/F06-checkout`
   - `fix/<short-description>`
   - `docs/<short-description>`
   - `chore/<short-description>`
3. Commit in small steps using [Conventional Commits](https://www.conventionalcommits.org/).
4. Open a pull request early (draft is fine) and link the issue with `Closes #<number>`.
5. Merge when CI is green and the review in [Team rules](#team-rules-huy-lợi) is done. Use **Squash and merge**, then delete the branch.

`main` is always buildable. Never push directly to `main`; branch protection enforces this.

## Team rules (Huy, Lợi)

- **Branches:** `feat/F0x-short-name` from `main` (for example `feat/F06-circulation`).
- **Merging:** only through a pull request, and only when both CI checks (backend, frontend) are green. Huy reviews every PR from Lợi. Huy's PRs merge on green CI without a review.
- **Shared code:** after the common skeleton PR, only Huy changes `com.library.common` and `com.library.config`. A PR from Lợi that touches them, or adds a migration, must be reviewed by Huy. Ask Huy for a change there instead of editing it.
- **API contract:** `docs/07-api-conventions.md` and the feature specs in `docs/features` are the contract: paths, field names and error codes. Every screen calls the real backend; there is no mock API. If a spec and the code disagree, ask Huy to decide.
- **Errors:** throw `ApiException` with a code from `docs/07-api-conventions.md` (Error codes). Catch `DataIntegrityViolationException` for unique constraints and throw a `409` with its code.
- **Who is calling:** `CurrentUser.require()` in services, `@AuthenticationPrincipal CurrentUser` in controllers, `@WithLibraryUser(id, role)` in tests.
- **Security:** every endpoint needs a token except those in `PublicEndpoints`. Check roles on controller methods with `@PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")`; `hasRole('LIBRARIAN')` alone shuts out Admins. In a `@WebMvcTest`, add `@ImportSecurityConfig` (test package `com.library.support`) to run the project's security rules; without it Spring Boot's default security applies instead.
- **Audit:** call `AuditService.record(action, entityType, entityId, details)` for the actions F13 lists, from a `@Transactional` service method. The entry is written in that transaction, so a rolled-back action leaves none, and a call outside a transaction throws. Record types are `LOAN`, `FINE`, `USER`, `SETTING`, `COPY`, `BOOK` and `RESERVATION`. In unit tests, mock `AuditService`.
- **Time:** inject `java.time.Clock` (or `LibraryTime`) instead of calling `LocalDate.now()`.
- **Migrations:** `V1`–`V14` (`db/migration`) and `V15` (`db/demo`, demo data for the running app, not loaded by tests) are applied and never edited. New migrations use your own number range, so two branches never claim the same version:

  | Person | Versions |
  | --- | --- |
  | Huy | `V16`–`V29` (`V15` is the demo history in `db/demo`) |
  | Lợi | `V30`–`V39` |

- **Repositories:** each domain owner keeps their repositories. Count or summary queries over another person's tables go in a query class in your own package (for example `user.query.UserStatsQuery`, `report.ReportRepository`).

## Commit messages

```
<type>(<optional scope>): <summary in imperative mood>
```

Types: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`, `ci`.

Examples:

```
feat(circulation): add checkout endpoint
fix(frontend): show error when login fails
test(catalog): cover duplicate ISBN validation
chore: bump Spring Boot to 4.1.3
```

## Code style

- Formatting basics come from `.editorconfig`; configure your IDE to respect it.
- **Backend (Java):** standard Java conventions, 4-space indent, no wildcard imports. Organise code by feature package (`com.library.<feature>`), with `controller`, `service`, `repository`, `entity` and `dto` inside. Return DTOs from controllers, never entities.
- **Frontend (React):** Prettier and ESLint are configured. Run `npm run format` and `npm run lint` before pushing.
- **Database:** every schema change is a new Flyway migration in `backend/src/main/resources/db/migration`, named `V<n>__<feature>_<what>.sql`. Never edit a migration that has already been applied.

## Before you open a PR

```bash
# backend
cd backend && ./mvnw verify        # PowerShell: .\mvnw.cmd verify

# frontend
cd frontend && npm run lint && npm run format:check && npm run build
```
