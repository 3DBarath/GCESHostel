# End-to-end tests (isolated)

These scripts drive the real GCESHostel server, Mess Reduction and Outpass through
their HTTP APIs, the same calls GCES Office, the Android app and the web apps make.
They read the database only to check results; workflow records are never written to it directly.

`run-isolated.js` always works on its own database, `hosteldb_e2e` (any name it
touches must end in `_e2e`). It also starts its own copies of the three servers
on ports 11000, 18080 and 15000. A running installation and its `hosteldb` are
never used.

## Prerequisites

- A PostgreSQL server you can create databases on: `E2E_PG_HOST`, `E2E_PG_PORT`,
  `E2E_PG_USER`, `E2E_PG_PASSWORD` (default `127.0.0.1:55432`, `postgres`/`postgres`).
- Java 21 (`JAVA_HOME`), and the built servers: `./gradlew :server:bootJar`
  in GCESHostel and `mvn package` in `messreduction/server`. Outpass runs from
  `GCES_Kaveri_Hostel/backend`, with its `npm install` done.
- `npm install` in this folder (`pg`, `bcryptjs`).

The servers get random secrets on every run, and every key the applications read
from `.env` is overridden, so no real credentials or notification services are
used.

## Runs

```bash
node run-isolated.js fresh
```

1. Creates an empty database.
2. Builds the schema the way a new installation does: the GCESHostel entities, then
   every Flyway migration; Mess Reduction; then Outpass `migrate.js`.
3. Creates the first Office administrator (OFF001) and developer administrator (DEV001).
   No API can create the first administrator.
4. Runs, in order: staff and student onboarding, Mess Reduction sign-in and the full
   request approval chain, Outpass approvals, single sign-on, the Outpass guards and
   the Mess Reduction access guards.

All dates are relative to today, so the run can be repeated on any day.

```bash
node run-isolated.js freeze --from <database>   # once: copy a prepared database to hosteldb_e2e_fixture
node run-isolated.js fixture
```

Each `fixture` run:

1. Recreates `hosteldb_e2e` from the frozen fixture.
2. Applies any pending migrations, as a deployment would.
3. Runs the scenarios that need billing history (a finalized month, token history,
   approved Mess Reduction requests): admission and exit with billing, central settings,
   the round-3 lifecycle, planned departure, extra-request, Outpass rule and audit
   checks, the fixes from the server-side review (role-change audit, clearing a stay
   date, the 4-year date limit, auto-accept attribution), and department promotion and graduation (which removes students, so it runs
   only on the copy).

Every run starts from the same fixture, so results repeat. These scenarios are
written for the November and December 2026 billing months in the fixture.

`--only=16,18` limits a run to the scripts whose names start with those numbers.

Each run writes the server logs, each script's output, the evidence files and a
`summary.json` (including the applied migrations) to `.run/<time>/`.
