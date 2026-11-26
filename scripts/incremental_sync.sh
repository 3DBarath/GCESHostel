#!/usr/bin/env bash
set -euo pipefail
# Incremental bidirectional sync - no --clean, no full rewrite
# Usage: ./incremental_sync.sh [push|pull|auto]  # default auto = last-write-wins both ways
# Works with bare postgres (no docker), just needs psql + python3 + psycopg2

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"
if [ -f "$SCRIPT_DIR/app.env" ]; then ENV_FILE="$SCRIPT_DIR/app.env"
elif [ -f "$PROJECT_ROOT/app.env" ]; then ENV_FILE="$PROJECT_ROOT/app.env"
elif [ -f "$PROJECT_ROOT/server/.env" ]; then ENV_FILE="$PROJECT_ROOT/server/.env"
else ENV_FILE="$SCRIPT_DIR/app.env"; fi

MODE="${1:-auto}" # push=local->cloud, pull=cloud->local, auto=bidirectional last-write-wins

# --- load creds (same logic as sync_to_cloud.sh) ---
DB_URL_VAL=$(grep -E '^DB_URL=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
DB_USER_VAL=$(grep -E '^DB_USERNAME=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
DB_PASS_VAL=$(grep -E '^DB_PASSWORD=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
C_URL_VAL=$(grep -E '^CLOUD_DB_URL=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
C_USER_VAL=$(grep -E '^CLOUD_DB_USERNAME=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
C_PASS_VAL=$(grep -E '^CLOUD_DB_PASSWORD=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
L_USER_VAL=$(grep -E '^LOCAL_DB_USERNAME=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
L_PASS_VAL=$(grep -E '^LOCAL_DB_PASSWORD=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
SYNC_ENABLED_VAL=$(grep -E '^SYNC_ENABLED=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)

# Effective SYNC_ENABLED: env var takes precedence over file
EFFECTIVE_SYNC="${SYNC_ENABLED:-$SYNC_ENABLED_VAL}"
EFFECTIVE_DB_URL="${DB_URL:-$DB_URL_VAL}"

# Only primary runs sync - Render must have SYNC_ENABLED=false (check AFTER loading file)
if [ "${EFFECTIVE_SYNC:-}" = "false" ]; then echo "SYNC_ENABLED=false -> skip (cloud instance)"; exit 0; fi
if [ -n "${EFFECTIVE_DB_URL:-}" ] && [[ "$EFFECTIVE_DB_URL" == *"supabase"* || "$EFFECTIVE_DB_URL" == *"pooler.supabase"* ]]; then echo "DB_URL points to cloud -> skip sync on cloud instance"; exit 0; fi

CLOUD_PASS="${C_PASS_VAL:-$DB_PASS_VAL}"; CLOUD_USER="${C_USER_VAL:-$DB_USER_VAL}"
LOCAL_USER="${L_USER_VAL:-${DB_USER_VAL:-}}"; LOCAL_PASS="${L_PASS_VAL:-${DB_PASS_VAL:-}}"
LOCAL_HOST="127.0.0.1"; LOCAL_PORT="5432"; LOCAL_DB="hosteldb"
CLOUD_HOST=""; CLOUD_PORT="5432"; CLOUD_DB="postgres"
TARGET_URL="${C_URL_VAL:-$DB_URL_VAL}"
if [[ "$TARGET_URL" =~ jdbc:postgresql://([^:/]+):?([0-9]*)/([^?]+) ]]; then
  h="${BASH_REMATCH[1]}"; p="${BASH_REMATCH[2]}"; d="${BASH_REMATCH[3]}"
  if [[ "$h" != "localhost" && "$h" != "127.0.0.1" ]]; then CLOUD_HOST="$h"; [ -n "$p" ] && CLOUD_PORT="$p"; [ -n "$d" ] && CLOUD_DB="$d"; fi
fi
if [ -z "$CLOUD_HOST" ] && [[ "$CLOUD_USER" =~ postgres\.(.+) ]]; then CLOUD_HOST="db.${BASH_REMATCH[1]}.supabase.co"; fi
[ -z "$CLOUD_HOST" ] && { echo "ERROR: Cannot resolve cloud host"; exit 1; }

LOCK="/tmp/gces_incremental_sync.lock"
exec 9>"$LOCK"; flock -n 9 || { echo "Another sync running, aborting"; exit 0; }

# --- discover tables ---
TABLES=$(PGPASSWORD="$LOCAL_PASS" psql -h "$LOCAL_HOST" -p "$LOCAL_PORT" -U "$LOCAL_USER" -d "$LOCAL_DB" -At -c \
  "SELECT tablename FROM pg_tables WHERE schemaname='public' AND tablename NOT IN ('flyway_schema_history','shedlock','sync_state') ORDER BY tablename;" 2>/dev/null || true)

if [ -z "$TABLES" ]; then echo "No tables found on local (is postgres running?)"; exit 1; fi

LAST_SYNC_FILE="$HOME/.cache/gces_last_sync"
LAST_SYNC=$(cat "$LAST_SYNC_FILE" 2>/dev/null || PGPASSWORD="$LOCAL_PASS" psql -h "$LOCAL_HOST" -p "$LOCAL_PORT" -U "$LOCAL_USER" -d "$LOCAL_DB" -At -c "SELECT last_sync_at FROM sync_state WHERE id=1" 2>/dev/null || echo "1970-01-01 00:00:00+00")
echo "Mode: $MODE | Last sync: $LAST_SYNC"
echo "Local: $LOCAL_HOST:$LOCAL_PORT/$LOCAL_DB  -> Cloud: $CLOUD_HOST:$CLOUD_PORT/$CLOUD_DB"

# Python helper is required - bash fallback removed (was broken: ON COMMIT DROP across sessions)
if ! command -v python3 >/dev/null 2>&1; then echo "ERROR: python3 required for incremental sync"; exit 1; fi
if ! python3 -c "import psycopg2" 2>/dev/null; then echo "ERROR: psycopg2-binary not installed (pip install psycopg2-binary)"; exit 1; fi

echo "Using python helper for delta sync..."
python3 - "$MODE" "$LAST_SYNC" "$LOCAL_HOST" "$LOCAL_PORT" "$LOCAL_DB" "$LOCAL_USER" "$LOCAL_PASS" "$CLOUD_HOST" "$CLOUD_PORT" "$CLOUD_DB" "$CLOUD_USER" "$CLOUD_PASS" <<'PY'
import os, sys, psycopg2, psycopg2.extras, datetime
mode, last_sync, lh, lp, ld, lu, lpw, ch, cp, cd, cu, cpw = sys.argv[1:13]
lp=int(lp); cp=int(cp)

def get_conn(host,port,db,user,pw):
    return psycopg2.connect(host=host,port=port,dbname=db,user=user,password=pw,connect_timeout=10)

def tables(conn):
    with conn.cursor() as cur:
        cur.execute("SELECT tablename FROM pg_tables WHERE schemaname='public' AND tablename NOT IN ('flyway_schema_history','shedlock','sync_state') ORDER BY tablename")
        return [r[0] for r in cur.fetchall()]

def cols_and_pk(conn, table):
    with conn.cursor() as cur:
        cur.execute("SELECT column_name FROM information_schema.columns WHERE table_schema='public' AND table_name=%s ORDER BY ordinal_position", (table,))
        cols=[r[0] for r in cur.fetchall()]
        cur.execute("""SELECT kcu.column_name FROM information_schema.table_constraints tc JOIN information_schema.key_column_usage kcu ON tc.constraint_name=kcu.constraint_name AND tc.table_name=kcu.table_name WHERE tc.table_name=%s AND tc.constraint_type='PRIMARY KEY' ORDER BY kcu.ordinal_position""",(table,))
        pk=[r[0] for r in cur.fetchall()]
        cur.execute("SELECT 1 FROM information_schema.columns WHERE table_schema='public' AND table_name=%s AND column_name='updated_at' LIMIT 1",(table,))
        has_updated=cur.fetchone() is not None
        return cols, pk, has_updated

def disable_user_triggers(dst, table):
    try:
        with dst.cursor() as cur:
            cur.execute(f'ALTER TABLE "{table}" DISABLE TRIGGER USER')
        dst.commit()
        return True
    except Exception as e:
        dst.rollback()
        print(f"  {table}: WARN DISABLE TRIGGER USER failed ({e})")
        return False

def enable_user_triggers(dst, table):
    try:
        with dst.cursor() as cur:
            cur.execute(f'ALTER TABLE "{table}" ENABLE TRIGGER USER')
        dst.commit()
    except Exception as e:
        dst.rollback()
        print(f"  {table}: WARN ENABLE TRIGGER USER failed ({e})")

def sync_one(src, dst, table, last_sync):
    cols, pk, has_updated = cols_and_pk(src, table)
    if not cols:
        return 0
    if not has_updated:
        print(f"  {table}: SKIP (no updated_at, V48 not yet applied)")
        return 0
    cols_q = ",".join(f'"{c}"' for c in cols)
    pk_q = ",".join(f'"{c}"' for c in pk) if pk else None
    total=0
    offset=0
    triggers_disabled = False
    try:
        while True:
            with src.cursor() as cur:
                # parameterized WHERE to avoid injection
                cur.execute(f'SELECT {cols_q} FROM "{table}" WHERE "updated_at" > %s ORDER BY "updated_at" ASC LIMIT 5000 OFFSET %s', (last_sync, offset))
                rows = cur.fetchall()
                if not rows:
                    if offset==0: print(f"  {table}: 0 deltas")
                    break
                if not triggers_disabled:
                    triggers_disabled = disable_user_triggers(dst, table)
                with dst.cursor() as dcur:
                    placeholders = ",".join(["%s"]*len(cols))
                    if pk_q:
                        set_clause = ",".join(f'"{c}"=EXCLUDED."{c}"' for c in cols if c not in pk)
                        if not set_clause: set_clause = f'"{cols[0]}"=EXCLUDED."{cols[0]}"'
                        sql = f'INSERT INTO "{table}" ({cols_q}) VALUES ({placeholders}) ON CONFLICT ({pk_q}) DO UPDATE SET {set_clause} WHERE EXCLUDED."updated_at" > "{table}"."updated_at"'
                        psycopg2.extras.execute_batch(dcur, sql, rows, page_size=500)
                    else:
                        sql = f'INSERT INTO "{table}" ({cols_q}) VALUES ({placeholders}) ON CONFLICT DO NOTHING'
                        psycopg2.extras.execute_batch(dcur, sql, rows, page_size=500)
                dst.commit()
                total+=len(rows)
                print(f"  {table}: {len(rows)} rows (offset {offset})")
                if len(rows) < 5000:
                    break
                offset+=5000
    finally:
        if triggers_disabled:
            enable_user_triggers(dst, table)
    return total

try:
    local = get_conn(lh,lp,ld,lu,lpw)
    cloud = get_conn(ch,cp,cd,cu,cpw)
except Exception as e:
    print(f"DB connect failed: {e}"); sys.exit(1)

total=0
errors=0
if mode in ("push","auto"):
    print(f"[push] local -> cloud (deltas since {last_sync})")
    for t in tables(local):
        try: total+=sync_one(local, cloud, t, last_sync)
        except Exception as e: errors+=1; print(f"  {t}: ERROR {e}"); cloud.rollback()
if mode in ("pull","auto"):
    if mode=="auto": print(f"[pull] cloud -> local (last-write-wins)")
    else: print(f"[pull] cloud -> local")
    for t in tables(cloud):
        try: total+=sync_one(cloud, local, t, last_sync)
        except Exception as e: errors+=1; print(f"  {t}: ERROR {e}"); local.rollback()
print(f"Done. Total delta rows synced: {total} (errors: {errors})")
if errors > 0:
    print("WARNING: Partial failure occurred; NOT advancing last_sync_at watermark.")
    sys.exit(1)
now = datetime.datetime.now(datetime.timezone.utc)
now_str = now.isoformat()
cache_path = os.path.join(os.path.expanduser("~"), ".cache", "gces_last_sync")
os.makedirs(os.path.dirname(cache_path), exist_ok=True)
with open(cache_path, "w") as f:
    f.write(now_str)
for conn, name in [(local,"local"),(cloud,"cloud")]:
    try:
        with conn.cursor() as c: c.execute("UPDATE sync_state SET last_sync_at=%s, last_sync_direction=%s WHERE id=1",(now,mode)); conn.commit()
    except Exception as e: print(f"Failed to update {name} sync_state: {e}")
PY

echo "Incremental sync ($MODE) completed at $(date -u +%FT%TZ)"
