# Splitter

[![CI](https://github.com/paulsuhani1909/expense-splitter/actions/workflows/ci.yml/badge.svg)](https://github.com/paulsuhani1909/expense-splitter/actions/workflows/ci.yml)

A Splitwise-style app for roommates and trip groups, built around how Indians actually settle up: **UPI**.
Add shared expenses, split them equally, by exact amount or by percentage, see who owes whom, and settle
with a tap-to-pay UPI link.

**Live demo:** https://expense-splitter-delta-rosy.vercel.app

The API runs on Render's free plan, so it sleeps when idle. After a quiet spell the first request can take two to three minutes while Spring Boot starts. If it is slow or fails, wait a little and refresh.

<p>
  <img src="docs/screenshots/expenses.png" width="190" alt="Group page with balance banner and expenses">
  <img src="docs/screenshots/balances.png" width="190" alt="Who owes what, with suggested payments">
  <img src="docs/screenshots/insights.png" width="190" alt="Monthly insights with spending by category">
  <img src="docs/screenshots/add-expense.png" width="190" alt="Add expense form with split, repeat and receipt options">
</p>

<sub>Screenshots use sample data.</sub>

## What it does

- Sign up and log in (JWT access and refresh tokens, bcrypt password hashing)
- Create groups, add roommates by email, admin and member roles
- Add expenses with three split types: **equal**, **exact amounts**, **percentages**
- Live balances per person, plus a **simplified list of payments** that settles everyone up
- Record a payment; the **recipient confirms** it before any balance changes
- Generate a **UPI deep link** (`upi://pay?...`) so the payer can open GPay / PhonePe prefilled
- **Repeating expenses** (weekly or monthly, like rent or wifi) that add themselves
- **Receipts**: attach a photo or PDF (up to 2 MB) to any expense
- **Email reminders**: a weekly nudge to people who owe money and a monthly summary, with an opt-out on the profile page
- **Monthly insights**: total, change on last month, spending by category, who paid what
- **CSV export** of expenses and settlements (opens cleanly in Excel and Google Sheets)

## How it fits together

```mermaid
flowchart LR
  subgraph Browser
    UI["React + TypeScript<br/>(Vite, TanStack Query)"]
  end
  subgraph Server
    API["Spring Boot 3 REST API<br/>JWT auth, validation"]
    DB[("PostgreSQL 16<br/>Flyway migrations")]
  end
  UI -- "JSON over HTTPS + Bearer token" --> API
  API -- "JPA / Hibernate" --> DB
```

Backend packages: `auth` (JWT, security), `group` (groups and membership), `expense` (expenses and split math),
`settlement` (balances, debt simplification, settlements, UPI links). Dependencies only point one way
(`settlement` → `expense` → `group`), so there are no circular dependencies. Newer packages: `recurring`, `notify` (email reminders), `summary` and `export` (insights and CSV), `jobs` (the daily job endpoint).

| Layer | Tech |
|---|---|
| Frontend | React 18, TypeScript, Vite, React Router 7, TanStack Query |
| Backend | Java 21, Spring Boot 3.4, Spring Security, Spring Data JPA |
| Database | PostgreSQL 16, Flyway migrations |
| Testing | JUnit 5, MockMvc integration tests, H2 in PostgreSQL mode |
| Hosting | Vercel (frontend), Render (API, Docker), Neon (PostgreSQL), GitHub Actions cron (daily job) |
| Delivery | Docker (multi-stage builds), Docker Compose, GitHub Actions CI |

## Run it

**Whole stack in containers** (needs Docker only):

```bash
docker compose --profile full up --build
```

Open http://localhost:3000. The API is on http://localhost:8080 and Swagger UI on http://localhost:8080/swagger-ui.html.

**Development mode** (hot reload):

```bash
docker compose up -d            # PostgreSQL on localhost:5432
mvn spring-boot:run             # API on http://localhost:8080

cd frontend
npm install
npm run dev                     # UI on http://localhost:5173 (Vite forwards /api to the API)
```

**Tests:** `mvn test` runs the backend suite (in-memory H2, no Docker needed).
`cd frontend && npm test` runs the frontend suite (Vitest + Testing Library), and `npm run build` type-checks and builds it. CI runs all of these on every push.

Environment variables (all have local defaults): `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` (32+ characters),
`CORS_ALLOWED_ORIGINS` (comma-separated origins allowed to call the API from a browser), `COOKIE_SECURE` (default `true`; set `false` only when testing over plain http), `PORT`.

Optional, for the scheduled features: `JOB_TOKEN` (24+ random characters; the daily job endpoint is switched off without it),
`APP_URL` (the frontend address, linked from emails), `RESEND_API_KEY` and `EMAIL_FROM` (without a key, emails are written to the server log instead of being sent).
The `daily-job.yml` GitHub Action calls `POST /api/v1/internal/jobs/daily` once a day with the token from a repository secret named `JOB_TOKEN`.
Always set `JWT_SECRET` in any deployed environment. The frontend calls `/api/v1` on its own address by default (`VITE_API_BASE_URL` can override it at build time).

## API quick tour

```bash
curl -s -X POST localhost:8080/api/v1/auth/signup -H 'Content-Type: application/json' \
  -d '{"name":"Asha","email":"asha@example.com","password":"password123"}'

curl -s localhost:8080/api/v1/users/me -H "Authorization: Bearer <accessToken>"

# Create a group (you become its admin)
curl -s -X POST localhost:8080/api/v1/groups -H "Authorization: Bearer <accessToken>" \
  -H 'Content-Type: application/json' -d '{"name":"Flat 4B"}'

# Add a member by email (must already have an account)
curl -s -X POST localhost:8080/api/v1/groups/<groupId>/members -H "Authorization: Bearer <accessToken>" \
  -H 'Content-Type: application/json' -d '{"email":"ben@example.com"}'

# Add an expense, split equally between two user ids
curl -s -X POST localhost:8080/api/v1/groups/<groupId>/expenses -H "Authorization: Bearer <accessToken>" \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: some-unique-string' \
  -d '{"amountPaise":1000,"description":"Groceries","splitType":"EQUAL","expenseDate":"2026-12-10","participantUserIds":[1,2]}'

# See who owes what
curl -s localhost:8080/api/v1/groups/<groupId>/balances -H "Authorization: Bearer <accessToken>"

# See the minimal set of payments that would settle everyone up
curl -s localhost:8080/api/v1/groups/<groupId>/simplify -H "Authorization: Bearer <accessToken>"

# Record that you paid someone back (outside the app, e.g. via UPI) -- starts PENDING
curl -s -X POST localhost:8080/api/v1/groups/<groupId>/settlements -H "Authorization: Bearer <accessToken>" \
  -H 'Content-Type: application/json' -d '{"toUserId":2,"amountPaise":50000}'

# The recipient confirms the money actually arrived -- only then does the balance change
curl -s -X POST localhost:8080/api/v1/settlements/<settlementId>/confirm -H "Authorization: Bearer <recipientToken>"

# The payer can get a tap-to-pay UPI link for a settlement (needs the recipient's upiId set on their profile)
curl -s localhost:8080/api/v1/settlements/<settlementId>/upi-link -H "Authorization: Bearer <accessToken>"
```

## Design decisions

- **Money is `BIGINT` paise**, never floating point. Splits that do not divide evenly assign the remainder paise to the first members so shares always sum exactly.
- **Tokens.** Access token 15 minutes (kept in page memory only), refresh token 7 days (an httpOnly, Secure, SameSite=Lax cookie scoped to `/api/v1/auth`, so scripts cannot read it and it is only sent to the auth endpoints). The refresh and logout endpoints also require an `X-Requested-With` header as a second guard against cross-site requests. The page and the API share one address (Vercel forwards `/api` to Render; nginx and the Vite dev server do the same), so there is no cross-site cookie to be blocked by browsers like Safari. Each token carries a `type` claim, so a refresh token cannot be used as an access token or the other way round.
- **Same error for unknown email and wrong password** on login, so the API does not reveal which emails have accounts.
- **Login rate limiting (`LoginAttemptLimiter`)**: 5 failed logins for the same email within 15 minutes locks that email out for the rest of the window (HTTP 429 with a `Retry-After` header), even if the correct password is then entered; a successful login clears the count, and failures for unknown emails count too so lockouts don't reveal which emails exist. The counter lives in memory, which is right for one server; with several instances it would move to Redis or the database. Trade-off: someone can deliberately lock a known email out for 15 minutes. Limiting by IP as well would reduce that, but behind a proxy it needs trusted forwarded-IP handling.
- **One error shape** for every failure: `{timestamp, status, code, message, fieldErrors?}`.
- **Flyway owns the schema**; Hibernate only validates it (`ddl-auto: validate`).
- **Idempotency keys**: send an `Idempotency-Key` header on expense creation; a retried request with the same key returns the original expense instead of creating a duplicate (also safe against two near-simultaneous requests racing each other, via the unique DB constraint).
- **Split math (`SplitCalculator`)** is pure and unit-tested on its own: EQUAL hands leftover paise to the first participants; EXACT requires shares to sum exactly to the amount; PERCENTAGE uses the largest-remainder method so rounding never loses or invents a paisa.
- **Who can edit an expense**: only the person who paid for it, or a group admin. Anyone else gets a 403.
- **Removing a member** is blocked while their net balance in the group is non-zero, so a half-settled roommate can't quietly disappear from the ledger.
- **Debt simplification (`DebtSimplifier`)** is a greedy algorithm: repeatedly match whoever is owed the most against whoever owes the most. A group of *n* people needs at most *n* − 1 payments this way. It is simple and fast, but not always the mathematically minimal number of payments — true minimality is an NP-hard subset-sum problem — and the README says so rather than overclaiming.
- **Settlements are two-step on purpose**: the payer records a settlement (`PENDING`), and only the *recipient* confirming it (`CONFIRMED`) actually changes anyone's balance. This stops someone from wiping their own debt by just claiming they paid.
- **Confirming a settlement takes a pessimistic row lock** (`SELECT ... FOR UPDATE` via `@Lock(PESSIMISTIC_WRITE)`), so two near-simultaneous confirm requests can't both apply — and confirming an already-confirmed settlement is a harmless no-op, not an error, which makes retries safe.
- **Balances include confirmed settlements**: `netBalance = paid − owed + settlementsPaid − settlementsReceived`, all computed in one place (`BalanceService`) so expenses, balances, member-removal checks and debt simplification can never disagree with each other.

- **Repeating expenses are dated from the start date, not from the previous one.** A rule that starts on 31 January lands on 28 February, then 31 March (not 28 March). Each occurrence has its own idempotency key (`rec-<rule>-<n>`), so re-running the daily job, or two overlapping runs, can never add a bill twice; a server that was asleep for weeks catches up (at most 12 bills per run).
- **Scheduling lives outside the server.** Free hosting sleeps, so an in-app timer would silently not fire. A GitHub Actions cron calls a token-protected endpoint instead, first redeploying the server through a Render deploy hook if it is asleep (automated requests do not reliably wake a free service) (constant-time token comparison; the endpoint answers 404 when no token is configured).
- **Reminders are claimed before they are sent.** A unique row per (group, person, kind, period) means the same weekly or monthly email is never sent twice, even if two jobs overlap; if sending fails the claim is released so the next run retries.
- **Receipts are checked by their contents, not their names.** The file's first bytes must be JPEG, PNG, WebP or PDF, the stored name is generated, and downloads carry `nosniff` and a sandboxing CSP header. They are stored in PostgreSQL (2 MB cap) to avoid another account to set up; at larger scale this would move to object storage.
- **CSV cells that start with `=`, `+`, `-` or `@` are prefixed with a quote**, so a malicious expense description cannot run as a spreadsheet formula.
- **Sessions can be ended.** Every refresh token is stored by its random id. Using one revokes it and issues a new one (rotation); presenting an already-used token more than 10 seconds later looks like a stolen copy and ends all of that user's sessions. "Log out" revokes the current session and "Log out on all devices" revokes every one. Access tokens already issued still work until they expire (15 minutes), the usual trade-off of stateless access tokens.
- **Dates use India time** (one shared `Clock`), so "this month" and "today" do not flip at 5:30 am.

## Known gaps


- The short-lived access token is held in page memory, so a script injected into the page could still use it for up to 15 minutes. The long-lived refresh token is not readable by scripts (httpOnly cookie).
- The app generates UPI links but cannot verify that a payment really happened, which is why the recipient has to confirm it.
- Frontend tests cover the money helpers, the balance, settle-up and insights screens; there are no browser-level end-to-end tests in CI (those were run by hand).
- Login rate limiting is per email and in memory (see above), so it resets when the server restarts or sleeps.
- `npm audit` still reports two issues in Vitest's test runner (a dev-only tool that is never shipped to users); fixing them means a major Vitest upgrade that currently breaks `npm install` on npm 10, so it is left for later.
- Email only reaches real inboxes once a `RESEND_API_KEY` is set (Gmail or other SMTP is not an option on Render's free plan, which blocks outbound SMTP ports; a provider's HTTPS API is needed). Resend's free plan allows 100 emails a day and 3,000 a month, and sending to people other than yourself needs a domain you have verified with them.
- Receipts live in the database, so a lot of large receipts would grow it quickly on a free-tier database.

## License

MIT. See [LICENSE](LICENSE).
