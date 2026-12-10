# Expense Splitter API

Splitwise-style backend for roommates and trip groups. Spring Boot 3.4, Java 21, PostgreSQL, Flyway, JWT.

**Status: week 3.** Done: project setup, Flyway schema, signup / login / refresh with JWT, profile endpoints,
global error handling, Swagger UI; groups and membership (admin/member roles); expenses with EQUAL, EXACT and
PERCENTAGE splits (paise-exact, never a floating remainder); per-group balances (now including settlements);
idempotency keys on expense and settlement creation; payer-or-admin permission checks; debt simplification;
settlements with a pessimistic-lock confirm step; UPI deep links.
Next (week 4): the React frontend.

## Run it

```bash
docker compose up -d            # PostgreSQL on localhost:5432
mvn spring-boot:run             # API on http://localhost:8080
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- Run the tests: `mvn test` (uses in-memory H2 in PostgreSQL mode, no Docker needed)

Environment variables (all have local defaults): `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` (32+ characters), `PORT`.
Always set `JWT_SECRET` in any deployed environment.

## Try it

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
- **Stateless JWT.** Access token 15 minutes, refresh token 7 days. Each token carries a `type` claim, so a refresh token cannot be used as an access token or the other way round.
- **Same error for unknown email and wrong password** on login, so the API does not reveal which emails have accounts.
- **One error shape** for every failure: `{timestamp, status, code, message, fieldErrors?}`.
- **Flyway owns the schema**; Hibernate only validates it (`ddl-auto: validate`).
- **Idempotency keys**: send an `Idempotency-Key` header on expense creation; a retried request with the same key returns the original expense instead of creating a duplicate (also safe against two near-simultaneous requests racing each other, via the unique DB constraint).
- **Split math (`SplitCalculator`)** is pure and unit-tested on its own: EQUAL hands leftover paise to the first participants; EXACT requires shares to sum exactly to the amount; PERCENTAGE uses the largest-remainder method so rounding never loses or invents a paisa.
- **Who can edit an expense**: only the person who paid for it, or a group admin. Anyone else gets a 403.
- **Removing a member** is blocked while their net balance in the group is non-zero, so a half-settled roommate can't quietly disappear from the ledger.
- **Debt simplification (`DebtSimplifier`)** is a greedy algorithm: repeatedly match whoever is owed the most against whoever owes the most. A group of *n* people needs at most *n* − 1 payments this way. It is simple and fast, but not always the mathematically minimal number of payments — true minimality is an NP-hard subset-sum problem — and the README says so rather than overclaiming.
- **Settlements are two-step on purpose**: the payer records a settlement (`PENDING`), and only the *recipient* confirming it (`CONFIRMED`) actually changes anyone's balance. This stops someone from wiping their own debt by just claiming they paid.
- **Confirming a settlement takes a pessimistic row lock** (`SELECT ... FOR UPDATE` via `@Lock(PESSIMISTIC_WRITE)`), so two near-simultaneous confirm requests can't both apply — and confirming an already-confirmed settlement is a harmless no-op, not an error, which makes retries safe.
- **Balances now include confirmed settlements**: `netBalance = paid − owed + settlementsPaid − settlementsReceived`, all computed in one place (`BalanceService`) so expenses, balances, member-removal checks and debt simplification can never disagree with each other.

## Known gaps (planned)

- No login rate limiting yet (add Bucket4j or a gateway rule in week 5).
- Refresh tokens are not revocable yet (add a token table if you need logout-everywhere).
