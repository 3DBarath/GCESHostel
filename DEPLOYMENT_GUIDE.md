# Deployment guide: unified identity release

For the team that runs the hostel applications on the college's Fedora server.

This release spans four repositories, all on the branch `feature/unified-identity`:

| Repository | What runs from it |
|---|---|
| GCESHostel | GCESHostel server (Spring Boot, port 10000) and the Android app |
| messreduction | Mess Reduction server (Spring Boot, port 8080) and its web client |
| GCES_Kaveri_Hostel | Outpass backend (Node.js, port 5000) and its web frontend |
| GCESOffice | GCES Office web pages (static; published by its Firebase Hosting workflow) |

All three servers use the same PostgreSQL database, `hosteldb` (the `postgres:16`
container from `GCESHostel/docker-compose.yml`). Backups, the order migrations run in,
and recovery are covered in [DATABASE_OPERATIONS.md](DATABASE_OPERATIONS.md). Read it
before the first deployment.

## 1. What changes for users

- **One login for everything.** Staff and students sign in to Mess Reduction and Outpass
  with their GCES Hostel ID and password. Mess Reduction and Outpass no longer keep their
  own passwords. The shared Mess Reduction staff login is gone: each staff member signs
  in as themselves.
- **Staff responsibilities are set in GCES Office** (Staff, application access). This
  covers Mess Reduction positions and Outpass roles, such as faculty advisor, warden
  and controller.
- **Mess Reduction and Outpass rules are set in GCES Office** (Application settings).
  These include daily limits, the outing window and the extra-request approvals.
  Every change records who made it and why.
- **Admission and exit dates.** The office records a student's actual joining date and
  last day, including a departure planned in advance. Monthly mess bills charge by
  those dates.
- **Monthly mess billing, room records and the notification centre** are in GCES Office.
- **Audit trail.** Every administrative action records the staff member who did it.

### Changes from the server review (12 December 2026)

- Mess Reduction refuses a sign-in or session it cannot check against the central
  accounts (account disabled, password changed). It no longer lets it through. If
  `hosteldb` is unreachable, users see "try again in a few minutes".
- A staff role change in GCES Hostel is written to the admin audit log (`ROLE_CHANGE`) and
  takes effect at once.
- Changing the Mess Reduction auto-accept setting records who changed it. On first start
  Mess Reduction adds the column `updated_by` to its auto-accept settings table. Existing
  rows are kept.
- The Mess Reduction daily submission limit is created as a setting (value 3) if it is
  missing. Change it in GCES Office, Application settings.
- GCES Office: stay dates can be cleared, and the access editor cannot save while loading.
- New optional variable `MESSREDUCTION_ALLOW_QUERY_TOKEN` (see 2.2).
- The room gate still lets a request through when its own check fails, but now logs it as
  an ERROR (`Room gate check failed`). Report such lines.

### Mess halts, office verification and Mess Reduction in the app

- **Mess halts for groups of students (GCES Office, Mess billing).** In a draft month the
  office can enter halts for all students, a hostel, departments, years, or departments and
  years together. Halt days are charged to nobody in the group, with no holiday deduction.
  A day that is both a halt and an approved leave day counts once (as a halt day). The
  bills, rates, PDF and Excel reports show the halts. A halt that crosses months is
  entered in each month. Finalized months are not changed. Migration `V67` adds the column
  `mess_bill_periods.mess_halts` (empty list for existing months).
- **In-person verification before the office's final approval (Mess Reduction).** When a
  request reaches the hostel office, the student is told in the GCES Hostel app to come to
  the office with the latest mess bill payment receipt. The office records the visit,
  cleared dues and the receipt number, and only then can it approve, one by one or in bulk.
  The record keeps who checked and when. Payments are not recorded anywhere: the office
  checks the paper receipt. On first start Mess Reduction adds seven columns to
  `mr_reduction_form`; existing rows are kept, unverified.
  **Requests already waiting at the hostel office on the deployment day also need this
  check before approval.** Tell the office before deploying.
- **Mess Reduction for students inside the GCES Hostel app (native screen).** Profile,
  Services, University Services, Mess Reduction. The app uses its normal session and talks
  only to the GCESHostel server, which calls Mess Reduction for the signed-in student. All
  Mess Reduction rules stay in Mess Reduction. Staff keep using the Mess Reduction website.
  Student notices from Mess Reduction now also arrive in the app's notification inbox;
  migration `V68` adds the inbox category `MESS_REDUCTION`. Older app versions keep
  working (they open the website).
- Needs the two new variables in 2.2 (`MESSREDUCTION_API_URL`, `HOSTEL_API_URL`). Without
  them the app screen says Mess Reduction is not set up and notices stay in Mess Reduction.

## 2. Before the deployment day

### 2.1 Generate the shared secrets

The servers trust each other through signed sign-on links, so the matching values
below must be identical on both sides. Generate each one with `openssl rand -hex 32`.
Never reuse one value for two purposes.

| Secret | Set on | Must equal |
|---|---|---|
| `MESSREDUCTION_SSO_SECRET` | GCESHostel server | the same name on the Mess Reduction server |
| `OUTPASS_SSO_SECRET` | GCESHostel server | the same name on the Outpass backend |
| `JWT_SECRET` (Outpass) | Outpass backend | (its own; at least 32 characters) |
| `QR_SECRET` | Outpass backend | (its own; at least 32 characters) |

Both Outpass secrets must be at least 32 characters. Without `JWT_SECRET` nobody can sign
in. `QR_SECRET` is enforced only when `NODE_ENV=production`. Without that setting the
backend quietly uses a random key, and every issued gate-pass QR code stops working when
it restarts. Set both, and set `NODE_ENV=production`.

### 2.2 Environment variables

Set these wherever each service gets its environment on the Fedora server: a systemd
unit's `Environment=`/`EnvironmentFile=`, or the `.env` file the service reads. Keep
those files readable only by the service account (`chmod 600`).

**GCESHostel server**

| Variable | Change | Value |
|---|---|---|
| `OUTPASS_URL` | new | Address of the Outpass web app, for example `https://outpass.gces.net.in` |
| `OUTPASS_SSO_SECRET` | new | See 2.1 |
| `MESSREDUCTION_SSO_SECRET` | keep / set | See 2.1 |
| `MESSREDUCTION_ALLOW_QUERY_TOKEN` | new, optional | Default `true`. Older Android builds open Mess Reduction with the session token in the link. Each use logs the warning `old ?token= link`. Once the log no longer shows it, set `false` |
| `MESSREDUCTION_API_URL` | new | Address the GCESHostel server uses to call the Mess Reduction server, for example `http://localhost:8080` when both run on the same machine. Empty: `MESSREDUCTION_URL` is used |
| `MESSREDUCTION_STAFF_USERNAME`, `MESSREDUCTION_STAFF_PASSWORD`, `MESSREDUCTION_STAFF_ROLE`, `MESSREDUCTION_COOKIE_DOMAIN` | **removed** | Delete them. The shared staff login no longer exists |

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `PORT` and the other existing variables are unchanged.

**Mess Reduction server** (see `messreduction/server/.env.example`)

| Variable | Change | Value |
|---|---|---|
| `MESSREDUCTION_SSO_SECRET` | required | Same value as on the GCESHostel server |
| `APP_FRONTEND_URL` | required | Address of the Mess Reduction web client |
| `HOSTEL_DATABASE_URL`, `..._USERNAME`, `..._PASSWORD` | optional | Leave empty: Mess Reduction runs on `hosteldb` itself. Mess Reduction must be able to read the central account tables: students and staff cannot sign in to it when it can't |
| `HOSTEL_API_URL` | new | Address the Mess Reduction server uses to send student notices to the GCESHostel server, for example `http://localhost:10000`. Signed with `MESSREDUCTION_SSO_SECRET` |
| `MR_SEED_TEST_DATA` | new | `false` (anything else creates fake students; development only) |

**Outpass backend** (see `GCES_Kaveri_Hostel/backend/.env.example`)

| Variable | Change | Value |
|---|---|---|
| `DATABASE_URL` | **changed** | `postgresql://<user>:<password>@localhost:5432/hosteldb`. Outpass now lives in the shared database |
| `RUN_DB_MIGRATIONS` | new | `true` (creates and updates the `op_*` tables at start) |
| `JWT_SECRET`, `QR_SECRET` | required | See 2.1 |
| `NODE_ENV` | required | `production` (makes a missing or short `QR_SECRET` stop the server) |
| `OUTPASS_SSO_SECRET` | new | Same value as on the GCESHostel server |
| `OUTPASS_ALLOWED_GENDERS` | optional | For example `FEMALE` to admit only Kaveri hostel students; empty admits all |
| `OUTPASS_STAFF_SYNC_INTERVAL_MINUTES` | optional | Default `5` |

**Web clients** (Mess Reduction `client`, Outpass `frontend`): no new variables. Build them
as before (`npm ci && npm run build`).

### 2.3 Decisions to make before switching Outpass over

- **Old Outpass data.** Until now the Outpass backend used its own separate database.
  This release moves it into `hosteldb` and starts with empty `op_*` tables. It does
  **not** copy old outpass requests across. If the old Outpass system holds records
  you must keep, plan how to keep or export them before switching.
- **Old shared credentials.** An earlier version of `backend/.env.example` (still in the
  repository history) contained a real Neon database connection string with its
  password. If that Neon database still exists, change its password or delete it.

## 3. Deployment steps

Do this in a quiet period. Students cannot book tokens or submit requests while the
servers are stopped.

1. **Get the code.** In each of the four repositories:
   `git fetch && git checkout feature/unified-identity && git pull`
   (or the branch it was merged into).
2. **Build.** Java 21 is required for both Spring Boot servers.
   - GCESHostel server: `./gradlew :server:bootJar`. This gives `server/build/libs/server-<appVersion>.jar`.
     The existing `deploy.sh` (Render/Hugging Face) path is unchanged.
   - Mess Reduction: `cd server && ./mvnw package` (or `mvn package`). This gives
     `target/MessReduction-0.0.1-SNAPSHOT.jar`.
   - Outpass backend: `cd backend && npm ci`. The release adds the `pg` package.
   - Web clients: `npm ci && npm run build` in `messreduction/client` and
     `GCES_Kaveri_Hostel/frontend`.
3. **Stop all three servers**: GCESHostel, Mess Reduction and Outpass.
4. **Back up and prove the backup**, from the GCESHostel folder:
   ```bash
   PGUSER=hostel PGPASSWORD=... scripts/db_backup.sh --docker gces_postgres_local --label before-unified-identity
   PGUSER=hostel PGPASSWORD=... scripts/db_restore_check.sh ~/gces-backups/hosteldb_<time>_before-unified-identity.dump --docker gces_postgres_local
   ```
   Continue only if the second command ends with `PASS`. On Fedora with Podman, the
   `docker` command from the `podman-docker` package works the same way.
5. **Start the GCESHostel server first.** It applies database migrations V60 to V65:
   - staff application roles (V60)
   - mess billing (V61)
   - room records and notifications (V62)
   - hostel stays (V63)
   - the settings audit (V64)
   - planned departures (V65)

   Wait for `Started` in its log, then check:
   ```sql
   select version, success from flyway_schema_history order by installed_rank desc limit 6;
   ```
   All six rows must show `success = t`. If one does not, stop here and go to section 6.
6. **Start Mess Reduction.** Hibernate adds its new columns by itself. Mess Reduction's
   own `db/migration` files are not used (see DATABASE_OPERATIONS.md). Do not try to
   enable them.
7. **Start the Outpass backend.** It applies `0001` to `0003` and logs each one. Check:
   ```sql
   select name from op_schema_migrations order by name;
   ```
8. **Publish GCES Office** through its usual Firebase Hosting workflow, and deploy the two
   rebuilt web clients where they are served today.
9. **Release the Android app** only after the server is running. The new admission, exit
   and planned-departure screens need the new server. Older builds on phones also say
   1.14.4, so raise `appVersion` and `appVersionCode` in `gradle.properties` before
   building the release. Everyone can then tell the new app from the old one. The server
   jar's file name changes with it.

## 4. Checks after deployment

- Sign in to GCES Office as an office administrator. Open Students, Mess billing (current
  month) and Application settings. Each page must load without errors.
- From GCES Office, open Mess Reduction and Outpass through their links. You should arrive
  signed in, without a second password prompt.
- A student signs in to Mess Reduction and to Outpass with their GCES Hostel register
  number and password.
- A warden signs in to Outpass and sees the pending requests.
- A student opens Profile, Services, Mess Reduction in the updated app and sees their
  requests. A request moved to the hostel office puts "Visit the hostel office" in the
  student's app inbox. If it does not, search the Mess Reduction log for
  `could not be sent to the GCES Hostel app`.
- The office opens a request at its stage: "Confirm reduction" stays disabled until the
  in-person check is saved.
- Mess billing, current month: the "Mess halts for a group of students" section loads its
  department list.
- Watch each server's log for errors for the first hour.
- On the GCESHostel server, search the log for `old ?token= link` over the first weeks
  (see `MESSREDUCTION_ALLOW_QUERY_TOKEN`) and for `Room gate check failed`.

## 5. First tasks for the hostel office

These are data entries, not technical steps, but the applications depend on them:

1. **Assign Mess Reduction positions** to each staff member in GCES Office (Staff,
   application access). Until this is done, no staff member can sign in to Mess
   Reduction. Outpass roles already recorded by an earlier deployment are carried over
   automatically. Check them on the same page.
2. **Check the Mess Reduction and Outpass settings** in Application settings. The starting
   values are the rules the applications enforced before, so nothing changes until
   someone edits them.
3. **Joining dates.** Existing students are recorded as residents from before tracking
   began, so they are billed for full months as before. For a student who joined or left
   partway through a month, enter the actual date on the student's page. From now on,
   enter the joining date when adding a student and the last day when removing one.
   - The dates may be left empty when the student is added or removed, for example when
     the HEAD adds a student before the office knows the joining day. The month's bill
     then lists the student as missing a date and cannot be finalized until the office
     enters it. No date is assumed.
   - A date recorded by mistake can be cleared from the stay on the Mess billing page.
     Dates can be entered up to 4 years back, which covers a whole course.
4. **Planned departures.** A departure planned in advance ends the student's bill on the
   planned day in the preview. The month cannot be finalized while the plan is
   unconfirmed: after the student has left, remove them with that last day, or cancel
   the plan. This prevents a bill from being finalized on a plan that changed.

## 6. If something goes wrong

- A server does not start, or a check in section 4 fails: stop all three servers and
  read the error in the log. If a migration failed or data looks wrong, recover from the
  step 4 backup as described in DATABASE_OPERATIONS.md ("Recovering from a backup").
  Then start the previous versions of the applications.
- Migrations only move forward. Do not edit a migration file or delete rows from
  `flyway_schema_history` or `op_schema_migrations` to "retry" one.

## 7. Ongoing operations

- **Nightly backup.** Schedule `scripts/db_backup.sh` (for example 02:30 from cron or a
  systemd timer) and copy each file to a second machine. Run `db_restore_check.sh` on one
  backup a month. Details are in DATABASE_OPERATIONS.md. The cloud sync scripts are not
  backups.

## 8. Recommended, not part of this release

`docker-compose.yml` sets the database password in the file (`gceshostel123`) and
publishes port 5432 on every network interface. The release leaves it unchanged,
because changing it means changing the password everywhere it is used. When convenient:

- move the password to an environment file and change it;
- publish the port as `127.0.0.1:5432:5432` if nothing on another machine connects to the
  database;
- otherwise limit it with firewalld to the machines that need it.
