#!/usr/bin/env bash
# Proves a backup can be restored: restores it into a NEW scratch database and
# compares every table's row count with the backup's manifest.
#
#   scripts/db_restore_check.sh <backup.dump> [--docker <container>] [--keep]
#
# It never writes to an existing database: the target is always
# <db>_restore_check_<time>, created here and dropped afterwards (unless --keep,
# for example to inspect it or to promote it during a recovery; see
# DATABASE_OPERATIONS.md). Connection: PGHOST, PGPORT, PGUSER, PGPASSWORD
# (a role allowed to CREATE DATABASE), or --docker as in db_backup.sh.
set -euo pipefail

DUMP=""; DOCKER=""; KEEP=0
while [ $# -gt 0 ]; do
  case "$1" in
    --docker) DOCKER="$2"; shift 2 ;;
    --keep) KEEP=1; shift ;;
    -*) echo "unknown option $1" >&2; exit 2 ;;
    *) DUMP="$1"; shift ;;
  esac
done
[ -f "$DUMP" ] || { echo "usage: $0 <backup.dump> [--docker <container>] [--keep]" >&2; exit 2; }
MANIFEST="${DUMP%.dump}.manifest.txt"
[ -f "$MANIFEST" ] || { echo "manifest $MANIFEST not found" >&2; exit 2; }

want_sha="$(sed -n 's/^sha256: //p' "$MANIFEST")"
have_sha="$(sha256sum "$DUMP" | cut -d' ' -f1)"
[ "$want_sha" = "$have_sha" ] || { echo "FAIL: checksum differs from the manifest (file damaged or replaced)" >&2; exit 1; }
echo "Checksum matches the manifest"

SRC_DB="$(sed -n 's/^database: //p' "$MANIFEST")"
TARGET="${SRC_DB}_restore_check_$(date -u +%Y%m%d%H%M%S)"
case "$TARGET" in *_restore_check_*) ;; *) echo "refusing target $TARGET" >&2; exit 1 ;; esac

if [ -n "$DOCKER" ]; then
  run() { docker exec -i -e PGPASSWORD="${PGPASSWORD:-}" "$DOCKER" "$@"; }
  U=(-U "${PGUSER:-hostel}")
else
  run() { "$@"; }
  U=()
fi
# tr: psql on Windows ends lines with CRLF.
q() { run psql "${U[@]}" -d "$1" -X -v ON_ERROR_STOP=1 -At -c "$2" | tr -d '\r'; }

cleanup() {
  if [ "$KEEP" = 0 ]; then
    q postgres "drop database if exists \"$TARGET\"" > /dev/null && echo "Dropped scratch database $TARGET"
  else
    echo "Kept scratch database $TARGET"
  fi
}
q postgres "create database \"$TARGET\""
trap cleanup EXIT
echo "Restoring into scratch database $TARGET"
# --exit-on-error: a partial restore must fail the check, not pass quietly.
run pg_restore "${U[@]}" -d "$TARGET" --no-owner --no-privileges --exit-on-error < "$DUMP"

fail=0; n=0
while read -r table count; do
  [ -n "$table" ] || continue
  schema="${table%%.*}"; name="${table#*.}"
  got="$(q "$TARGET" "select count(*) from \"$schema\".\"$name\"")"
  n=$((n + 1))
  if [ "$got" != "$count" ]; then echo "MISMATCH $table: backup $count, restored $got"; fail=1; fi
done < <(sed -n '/^row_counts:/,$p' "$MANIFEST" | tail -n +2 | sed 's/^  //')

for key in gceshostel_flyway outpass_migrations; do
  want="$(sed -n "s/^$key: //p" "$MANIFEST")"
  case "$key" in
    gceshostel_flyway) got="$(q "$TARGET" "select coalesce(string_agg(version, ' ' order by installed_rank), '') from flyway_schema_history where success and version is not null" 2>/dev/null || echo none)" ;;
    outpass_migrations) got="$(q "$TARGET" "select coalesce(string_agg(name, ' ' order by name), '') from op_schema_migrations" 2>/dev/null || echo none)" ;;
  esac
  if [ "$want" != "$got" ]; then echo "MISMATCH $key: backup '$want', restored '$got'"; fail=1; fi
done

if [ "$fail" = 0 ]; then
  echo "PASS: $n tables restored with the same row counts; migration history matches"
else
  echo "FAIL: the restored database differs from the backup"; exit 1
fi
