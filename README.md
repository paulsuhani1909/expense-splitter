# Expense Splitter API

Splitwise-style backend for roommates and trip groups. Spring Boot 3.4, Java 21, PostgreSQL, Flyway, JWT.

**Status: week 2.** Done: project setup, Flyway schema, signup / login / refresh with JWT, profile endpoints,
global error handling, Swagger UI; groups and membership (admin/member roles); expenses with EQUAL, EXACT and
PERCENTAGE splits (paise-exact, never a floating remainder); per-group balances; idempotency keys on expense
creation; payer-or-admin permission checks.
Next (week 3): debt simplification, settlements, UPI deep links.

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

## Known gaps (planned)

- No login rate limiting yet (add Bucket4j or a gateway rule in week 5).
- Refresh tokens are not revocable yet (add a token table if you need logout-everywhere).
