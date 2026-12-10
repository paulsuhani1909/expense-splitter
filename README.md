# Expense Splitter API

Splitwise-style backend for roommates and trip groups. Spring Boot 3.4, Java 21, PostgreSQL, Flyway, JWT.

**Status: week 1.** Done: project setup, Flyway schema (all six tables plus audit log), signup / login / refresh with JWT,
profile endpoints (including UPI id), global error handling, Swagger UI, integration tests.
Next (week 2): groups, members, expenses and splits.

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
```

## Design decisions

- **Money is `BIGINT` paise**, never floating point. Splits that do not divide evenly assign the remainder paise to the first members so shares always sum exactly.
- **Stateless JWT.** Access token 15 minutes, refresh token 7 days. Each token carries a `type` claim, so a refresh token cannot be used as an access token or the other way round.
- **Same error for unknown email and wrong password** on login, so the API does not reveal which emails have accounts.
- **One error shape** for every failure: `{timestamp, status, code, message, fieldErrors?}`.
- **Flyway owns the schema**; Hibernate only validates it (`ddl-auto: validate`).
- **Idempotency keys** are in the schema now (unique per group) and will be enforced on expense and settlement creation in weeks 2 and 3.

## Known gaps (planned)

- No login rate limiting yet (add Bucket4j or a gateway rule in week 5).
- Refresh tokens are not revocable yet (add a token table if you need logout-everywhere).
