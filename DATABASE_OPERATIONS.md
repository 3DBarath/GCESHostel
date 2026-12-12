# Database backup, migration and recovery

GCESHostel, Mess Reduction and Outpass share one PostgreSQL database (`hosteldb`).
A backup or a restore therefore always covers all three applications together.

## What the database holds and who migrates it

| Application | Its tables | How its schema changes | History table |
|---|---|---|---|
| GCESHostel server | users, students, staffs, tokens, billing, stays, settings, ... | Flyway, `server/src/main/resources/db/migration/V*.sql`, at server start | `flyway_schema_history` |
| Mess Reduction | `mr_*` | Hibernate `ddl-auto=update` at start (adds tables and columns, never drops). Its `db/migration/V1-V7` Flyway files do not run: Spring Boot 4 needs the separate `spring-boot-flyway` module, which the project does not include. Do not add it without first setting `spring.flyway.baseline-version=7`, or Flyway would replay V2-V7 (column drops, table renames) on the existing tables. | none |
| Outpass | `op_*` | `backend/db/migrate.js` runs `backend/db/migrations/NNNN_*.sql` once each, at server start (`RUN_DB_MIGRATIONS`) | `op_schema_migrations` |

Rules:

- Never edit a migration that has already been applied anywhere. Add a new file instead.
- A new GCESHostel migration must be committed with its code. `.gitignore` excludes
  `*.sql` in general but explicitly keeps `server/src/main/resources/db/migration/*.sql`,
  so `git status` lists a new `V*.sql` like any other new file.
- Migrations only move forward. Rolling back means restoring the backup taken just before the deployment (see below).

## The cloud sync scripts are not backups

`scripts/incremental_sync.sh` (and `sync_to_cloud.sh` / `migrate_from_cloud.sh`, which
call it) copy rows between the local database and the cloud database, last write
wins. A mistaken update or deletion is copied to the other side too. Backups are
the `pg_dump` files described here, kept somewhere other than the database server.

## Taking a backup

```bash
# Using the PostgreSQL tools inside the docker-compose container (nothing to install):
PGUSER=hostel PGPASSWORD=... scripts/db_backup.sh --docker gces_postgres_local --label nightly

# Or with PostgreSQL client tools (same major version as the server or newer) on the host:
PGHOST=127.0.0.1 PGPORT=5432 PGUSER=hostel PGPASSWORD=... PGDATABASE=hosteldb scripts/db_backup.sh
```

It writes, in `BACKUP_DIR` (default `~/gces-backups`):

- `hosteldb_<UTC time>_<label>.dump`: the custom-format `pg_dump` of the whole database.
- `hosteldb_<UTC time>_<label>.manifest.txt`: the server version, the migrations applied
  for each application, the exact row count of every table, and the dump's SHA-256.

The script reads the dump back with `pg_restore --list` before reporting success.
With `BACKUP_KEEP_DAYS=30` it also removes its own backups older than 30 days, and
nothing else.

Schedule it daily, for example from cron at 02:30 (the applications' night
maintenance window). Copy each new file to a second place (another machine or
cloud storage). A backup that lives only on the database server is lost along
with that server. Keep at least the last 30 daily backups and the backup taken
before each deployment.

The applications can keep running during the nightly backup. The dump and the manifest's
row counts are read from one database snapshot (`pg_export_snapshot`), so they describe
the same moment even while rows are being written. Rows written during the backup are
in the next one.

The dump holds the database, not the server's login roles. `--no-owner` restores
every object as owned by the role that runs the restore. A new server therefore
needs only the application role (`POSTGRES_USER` in docker-compose creates it) before
restoring as that role.

## Proving a backup can be restored (do this monthly and after changing the setup)

```bash
PGUSER=hostel PGPASSWORD=... scripts/db_restore_check.sh ~/gces-backups/hosteldb_<time>.dump --docker gces_postgres_local
```

The script:

1. Checks the file's SHA-256 against the manifest.
2. Creates a **new** database, `hosteldb_restore_check_<time>`, and restores into it. It
   never touches `hosteldb` or any other existing database.
3. Compares every table's row count, and the migration history, with the manifest.
4. Drops the scratch database. Pass `--keep` to keep it.

## Deploying changes that include migrations

1. Announce the window and stop all three applications: GCESHostel server, Mess Reduction, Outpass.
2. Take a backup labelled for the release:
   `scripts/db_backup.sh --docker gces_postgres_local --label before-<version>`.
   Run `db_restore_check.sh` on it. Do not continue unless it reports PASS.
3. Start the **GCESHostel server** first. Its Flyway migrations create and alter the
   shared tables the other two read (users, students, staff roles, departments, stays,
   application settings). Wait for `Started` in its log. Then check that the newest
   `V*` in `flyway_schema_history` has `success = true`.
4. Start **Mess Reduction** (Hibernate adds any new `mr_*` columns).
5. Start **Outpass**. `migrate.js` applies new `op_*` files under an advisory lock. Check
   the new names in `op_schema_migrations`.
6. Check that each application works: sign in to each, open GCES Office, and open the current month's mess bill.

If any step fails, stop all three applications and recover from the step 2 backup (below).

## Recovering from a backup

The live database is never overwritten in place. Restore into a new database, check
it, then switch the applications to it.

1. Stop all three applications.
2. Restore the chosen backup and keep the result:
   `scripts/db_restore_check.sh <backup.dump> --docker gces_postgres_local --keep`.
   This reports PASS and keeps `hosteldb_restore_check_<time>`.
3. Keep the damaged database for investigation: rename it instead of dropping it.
   Then give the restored copy the live name:
   ```sql
   ALTER DATABASE hosteldb RENAME TO hosteldb_damaged_<date>;
   ALTER DATABASE hosteldb_restore_check_<time> RENAME TO hosteldb;
   ```
   (Run these from the `postgres` database with no application connected.)
4. Start the applications in the deployment order above and check that each works.
5. Work done after the backup was taken is not in the restored database: tokens booked,
   requests submitted, bills changed. Tell the office which time the data now runs up to.
   Re-enter only what can be checked against paper or other records.

## Test databases

The end-to-end suite (`tools/e2e`) only works on databases whose names end in `_e2e`.
`tools/e2e/README.md` explains how to run it.
