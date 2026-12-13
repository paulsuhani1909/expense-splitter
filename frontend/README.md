# Expense Splitter -- Web

React + TypeScript frontend for the [Expense Splitter API](../expense-splitter). Vite, React Router, TanStack
Query. No UI component library -- hand-written, mobile-first CSS.

**Status: week 4.** Auth flow (signup/login with JWT, automatic token refresh on 401), groups list, group
detail with members, expenses with all three split types (equal/exact/percentage), balances, debt
simplification suggestions, settlement create/confirm, UPI deep links, profile (UPI id).

This whole app was built and verified end to end against a mock backend with real browser automation
(Playwright) before being handed off, since the real Java backend couldn't be compiled in the sandbox it
was built in. Every screen below was actually clicked through, not just type-checked.

## Run it

You need the backend running first (see the main project's README for `docker compose up -d` and
`mvn spring-boot:run`), then:

```bash
npm install
cp .env.example .env    # defaults to http://localhost:8080/api/v1 -- edit if your API runs elsewhere
npm run dev              # http://localhost:5173
```

Open it on your phone: find your computer's local IP (`ipconfig getifaddr en0` on a Mac), run
`npm run dev -- --host`, and visit `http://<that-ip>:5173` from your phone on the same wifi. Your phone
also needs to reach the backend at that IP and port 8080, so you may need to change `VITE_API_BASE_URL`
in `.env` to `http://<that-ip>:8080/api/v1` for this to work from a phone.

`npm run build` produces a static `dist/` folder deployable to Vercel, Netlify, or any static host.

## How it's organized

```
src/
  api/
    client.ts       fetch wrapper: attaches the JWT, retries once on 401 after a silent token refresh
    tokenStore.ts    tokens live outside React (localStorage + a tiny pub/sub), so the fetch client
                     doesn't need to reach into a React context to read or refresh them
    hooks.ts         one React Query hook per backend endpoint
    types.ts         TypeScript types mirroring the backend's DTOs exactly
    money.ts         paise <-> rupee string conversions -- the ONLY place money math happens
  auth/AuthContext.tsx   exposes {isAuthenticated, user, logout} to the rest of the app
  pages/                 one file per route; pages/group/ holds the three GroupPage tabs
```

## Design decisions

- **Money is paise on the wire, rupees on screen, and never a float in between.** `money.ts` is the single
  choke point for the conversion, mirroring the backend's own "integers only" rule.
- **Tokens live outside React** (`tokenStore.ts`), so the plain `fetch` wrapper can read and refresh them
  without needing a React hook. The `AuthContext` just mirrors that external state into React via
  `useSyncExternalStore`.
- **A single in-flight refresh promise**: if several requests 401 at the same moment (e.g. a page that
  fires three queries at once after the access token expired), they all await the *same* refresh call
  instead of racing to refresh separately and invalidating each other's new token.
- **Idempotency keys are generated client-side** (`crypto.randomUUID()`) for every expense and settlement
  creation, matching the backend's idempotency support -- so a flaky connection that causes a retry can
  never double-create an expense.

## Known gaps (planned for week 5)

- Tokens are stored in `localStorage`, which is vulnerable to XSS. A production app would use an httpOnly
  cookie, but that needs backend changes (the backend issues JSON tokens, not cookies) -- a reasonable
  trade for a student project, and worth saying out loud in an interview.
- No offline support / optimistic updates -- every action waits for a round trip.
- No dark mode, though the CSS variables in `styles.css` make it a small addition.
