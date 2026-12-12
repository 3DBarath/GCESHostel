#!/usr/bin/env bash
# Full backup of the shared hostel database (GCESHostel, Mess Reduction and Outpass
# all live in it), with a manifest that lets a restore be checked.
#
#   scripts/db_backup.sh [--docker <container>] [--label <text>]
#
# Connection: the standard PGHOST, PGPORT, PGUSER, PGPASSWORD, PGDATABASE variables
# (PGDATABASE defaults to hosteldb). With --docker the dump is taken with the
# PostgreSQL tools inside that container (for example gces_postgres_local from
# docker-compose.yml), so nothing needs to be installed on the host.
#
# Output (BACKUP_DIR, default ~/gces-backups; keep it off the server's own disk too):
#   <db>_<UTC time>[_<label>].dump           custom-format pg_dump (all schemas, data, sequences)
#   <db>_<UTC time>[_<label>].manifest.txt   server version, applied migrations, row counts, SHA-256
#
# The dump is read back with pg_restore --list before the script reports success.
# Old backups are removed only when BACKUP_KEEP_DAYS is set, and only files this
# script wrote (matching <db>_*.dump / .manifest.txt) in BACKUP_DIR.
#
# The cloud sync scripts (incremental_sync.sh and friends) copy rows between two
# live databases; they are not backups: a bad change or a deletion is copied too.
set -euo pipefail
umask 077

DOCKER=""
LABEL=""
while [ $# -gt 0 ]; do
  case "$1" in
    --docker) DOCKER="$2"; shift 2 ;;
    --label) LABEL="$(printf '%s' "$2" | tr -c 'A-Za-z0-9_-' '_')"; shift 2 ;;
    *) echo "unknown option $1" >&2; exit 2 ;;
  esac
done

DB="${PGDATABASE:-hosteldb}"
DIR="${BACKUP_DIR:-$HOME/gces-backups}"
mkdir -p "$DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
BASE="$DIR/${DB}_${STAMP}${LABEL:+_$LABEL}"
DUMP="$BASE.dump"
MANIFEST="$BASE.manifest.txt"

if [ -n "$DOCKER" ]; then
  run() { docker exec -i -e PGPASSWORD="${PGPASSWORD:-}" "$DOCKER" "$@"; }
  CONN=(-U "${PGUSER:-hostel}" -d "$DB")
else
  run() { "$@"; }
  CONN=(-d "$DB")
fi
echo "Backing up $DB to $DUMP"
# The applications may be writing while the backup runs. The dump and the manifest's
# row counts must describe the same moment, or a sound backup would fail the restore
# check. A read-only REPEATABLE READ session exports its snapshot, pg_dump reads that
# snapshot, and the manifest queries run in the same session afterwards.
coproc SNAPSHOT { run psql "${CONN[@]}" -X -q -At -v ON_ERROR_STOP=1; }
# bash forgets the coprocess's descriptors and PID once it exits: keep copies.
SNAP_PID=$SNAPSHOT_PID
exec {SNAP_OUT}<&"${SNAPSHOT[0]}" {SNAP_IN}>&"${SNAPSHOT[1]}"
trap 'kill "$SNAP_PID" 2>/dev/null || true; rm -f "$DUMP.partial"' EXIT
echo "begin isolation level repeatable read read only; select pg_export_snapshot();" >&"$SNAP_IN"
read -r -t 60 SNAP <&"$SNAP_OUT" || { echo "could not open a snapshot session" >&2; exit 1; }
SNAP="${SNAP%$'\r'}"  # psql on Windows ends lines with CRLF

# Custom format: compressed, and pg_restore can restore all of it or single tables.
run pg_dump "${CONN[@]}" --snapshot="$SNAP" --format=custom --compress=6 --no-owner --no-privileges > "$DUMP.partial"
# The archive must be readable before it counts as a backup.
if [ -n "$DOCKER" ]; then
  docker exec -i "$DOCKER" pg_restore --list < "$DUMP.partial" > /dev/null
else
  pg_restore --list "$DUMP.partial" > /dev/null
fi
mv "$DUMP.partial" "$DUMP"

# Migration histories (when the table exists) and exact counts of every table, so a
# restore can be compared table by table. \gexec runs each generated statement.
cat >&"$SNAP_IN" <<'SQL'
select 'server_version: ' || current_setting('server_version');
select $q$select 'gceshostel_flyway: ' || coalesce(string_agg(version, ' ' order by installed_rank), '') from flyway_schema_history where success and version is not null$q$
 where to_regclass('flyway_schema_history') is not null
union all select $q$select 'gceshostel_flyway: none'$q$ where to_regclass('flyway_schema_history') is null \gexec
select $q$select 'outpass_migrations: ' || coalesce(string_agg(name, ' ' order by name), '') from op_schema_migrations$q$
 where to_regclass('op_schema_migrations') is not null
union all select $q$select 'outpass_migrations: none'$q$ where to_regclass('op_schema_migrations') is null \gexec
select 'row_counts:';
select format('select %L || '' '' || count(*) from %I.%I', '  ' || n.nspname || '.' || c.relname, n.nspname, c.relname)
  from pg_class c join pg_namespace n on n.oid = c.relnamespace
 where c.relkind in ('r','p') and n.nspname not in ('pg_catalog','information_schema') and n.nspname not like 'pg_toast%'
 order by n.nspname, c.relname \gexec
commit;
\q
SQL
exec {SNAP_IN}>&-
STATE="$(tr -d '\r' <&"$SNAP_OUT")"
wait "$SNAP_PID" || { echo "manifest queries failed" >&2; exit 1; }

{
  echo "database: $DB"
  echo "taken_at_utc: $STAMP"
  echo "label: ${LABEL:-}"
  echo "snapshot: $SNAP"
  echo "sha256: $(sha256sum "$DUMP" | cut -d' ' -f1)"
  echo "bytes: $(wc -c < "$DUMP" | tr -d ' ')"
  # server_version, the two migration lists, then row_counts: (kept last; the
  # restore check reads every line after it).
  printf '%s\n' "$STATE"
} > "$MANIFEST"

echo "Backup written: $DUMP ($(wc -c < "$DUMP" | tr -d ' ') bytes)"
echo "Manifest:       $MANIFEST"

if [ -n "${BACKUP_KEEP_DAYS:-}" ]; then
  find "$DIR" -maxdepth 1 -type f \( -name "${DB}_*.dump" -o -name "${DB}_*.manifest.txt" \) -mtime +"$BACKUP_KEEP_DAYS" -print -delete
fi
