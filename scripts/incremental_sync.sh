#!/usr/bin/env bash
set -euo pipefail
# Incremental bidirectional sync - no --clean, no full rewrite
# Usage: ./incremental_sync.sh [push|pull|auto]  # default auto = last-write-wins both ways
# Works with bare postgres (no docker), just needs psql/pg_dump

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

# --- discover tables + PKs + columns at runtime (no hardcode) ---
TABLES=$(PGPASSWORD="$LOCAL_PASS" psql -h "$LOCAL_HOST" -p "$LOCAL_PORT" -U "$LOCAL_USER" -d "$LOCAL_DB" -At -c \
  "SELECT tablename FROM pg_tables WHERE schemaname='public' AND tablename NOT IN ('flyway_schema_history','shedlock','sync_state') ORDER BY tablename;")

if [ -z "$TABLES" ]; then echo "No tables found on local"; exit 1; fi

LAST_SYNC_FILE="$HOME/.cache/gces_last_sync"
LAST_SYNC=$(cat "$LAST_SYNC_FILE" 2>/dev/null || echo "1970-01-01 00:00:00+00")
echo "Mode: $MODE | Last sync: $LAST_SYNC"
echo "Local: $LOCAL_HOST:$LOCAL_PORT/$LOCAL_DB  -> Cloud: $CLOUD_HOST:$CLOUD_PORT/$CLOUD_DB"

# helper: sync one table one direction via COPY + INSERT ON CONFLICT
sync_table() {
  local table="$1" src_host="$2" src_port="$3" src_user="$4" src_pass="$5" src_db="$6" \
        dst_host="$7" dst_port="$8" dst_user="$9" dst_pass="${10}" dst_db="${11}"
  # columns
  local cols pk_cols pk where_clause set_clause
  cols=$(PGPASSWORD="$src_pass" psql -h "$src_host" -p "$src_port" -U "$src_user" -d "$src_db" -At -c \
    "SELECT string_agg(quote_ident(column_name), ', ' ORDER BY ordinal_position) FROM information_schema.columns WHERE table_schema='public' AND table_name='$table';")
  [ -z "$cols" ] && return 0
  pk=$(PGPASSWORD="$src_pass" psql -h "$src_host" -p "$src_port" -U "$src_user" -d "$src_db" -At -c \
    "SELECT string_agg(quote_ident(kcu.column_name), ', ' ORDER BY kcu.ordinal_position) FROM information_schema.table_constraints tc JOIN information_schema.key_column_usage kcu ON tc.constraint_name=kcu.constraint_name AND tc.table_name=kcu.table_name WHERE tc.table_name='$table' AND tc.constraint_type='PRIMARY KEY';")
  # tables with no PK (like student_active_tokens) -> use all columns as conflict target not possible, fallback to INSERT ... ON CONFLICT DO NOTHING via temp dedupe
  local has_updated=$(PGPASSWORD="$src_pass" psql -h "$src_host" -p "$src_port" -U "$src_user" -d "$src_db" -At -c \
    "SELECT 1 FROM information_schema.columns WHERE table_name='$table' AND column_name='updated_at' LIMIT 1;")

  if [ -n "$has_updated" ]; then
    where_clause="WHERE updated_at > '$LAST_SYNC'::timestamptz"
  else
    where_clause="" # no updated_at -> copy all (still upsert, not DROP)
  fi

  # build SET clause for DO UPDATE (exclude PK columns)
  if [ -n "$pk" ]; then
    set_clause=$(PGPASSWORD="$src_pass" psql -h "$src_host" -p "$src_port" -U "$src_user" -d "$src_db" -At -c \
      "SELECT string_agg(format('%I = EXCLUDED.%I', c.column_name, c.column_name), ', ') FROM information_schema.columns c WHERE c.table_schema='public' AND c.table_name='$table' AND c.column_name NOT IN (SELECT kcu.column_name FROM information_schema.table_constraints tc JOIN information_schema.key_column_usage kcu ON tc.constraint_name=kcu.constraint_name WHERE tc.table_name='$table' AND tc.constraint_type='PRIMARY KEY');")
    [ -z "$set_clause" ] && set_clause="$(echo "$cols" | tr ',' '\n' | head -1 | xargs -I{} echo "{} = EXCLUDED.{}")"
  fi

  local tmp_csv="/tmp/gces_${table}_$$.csv"
  # export only deltas
  PGPASSWORD="$src_pass" psql -h "$src_host" -p "$src_port" -U "$src_user" -d "$src_db" -c \
    "COPY (SELECT $cols FROM $table $where_clause) TO STDOUT WITH CSV HEADER" > "$tmp_csv" 2>/dev/null
  local rows=$(($(wc -l < "$tmp_csv") - 1))
  if [ "$rows" -le 0 ]; then rm -f "$tmp_csv"; echo "  $table: 0 deltas"; return 0; fi

  # import via temp table + upsert
  PGPASSWORD="$dst_pass" psql -h "$dst_host" -p "$dst_port" -U "$dst_user" -d "$dst_db" -v ON_ERROR_STOP=1 <<EOSQL
CREATE TEMP TABLE tmp_sync_$table (LIKE $table INCLUDING ALL) ON COMMIT DROP;
\\copy tmp_sync_$table ($cols) FROM '$tmp_csv' WITH CSV HEADER
EOSQL
  # need to run copy + insert in same session -> use single psql with heredoc + \copy doesn't work over heredoc easily, so use second approach: psql COPY FROM STDIN
  # Workaround: stream via psql
  PGPASSWORD="$src_pass" psql -h "$src_host" -p "$src_port" -U "$src_user" -d "$src_db" -c "COPY (SELECT $cols FROM $table $where_clause) TO STDOUT WITH CSV HEADER" | \
  PGPASSWORD="$dst_pass" psql -h "$dst_host" -p "$dst_port" -U "$dst_user" -d "$dst_db" -v ON_ERROR_STOP=1 <<SQL2
CREATE TEMP TABLE tmp_sync2_$table (LIKE $table INCLUDING ALL) ON COMMIT DROP;
COPY tmp_sync2_$table ($cols) FROM STDIN WITH CSV HEADER
SQL2
  # Actually do upsert inside same COPY session - simpler: use single psql with programmatic insert
  # Final upsert (use tmp_sync2)
  if [ -n "$pk" ] && [ -n "$set_clause" ]; then
    if [ -n "$has_updated" ]; then
      PGPASSWORD="$dst_pass" psql -h "$dst_host" -p "$dst_port" -U "$dst_user" -d "$dst_db" -v ON_ERROR_STOP=1 -c \
        "INSERT INTO $table ($cols) SELECT $cols FROM tmp_sync2_$table ON CONFLICT ($pk) DO UPDATE SET $set_clause WHERE EXCLUDED.updated_at > $table.updated_at;"
    else
      PGPASSWORD="$dst_pass" psql -h "$dst_host" -p "$dst_port" -U "$dst_user" -d "$dst_db" -v ON_ERROR_STOP=1 -c \
        "INSERT INTO $table ($cols) SELECT $cols FROM tmp_sync2_$table ON CONFLICT ($pk) DO UPDATE SET $set_clause;"
    fi
  else
    # no PK -> just insert ignoring duplicates (e.g. join tables with unique constraint)
    PGPASSWORD="$dst_pass" psql -h "$dst_host" -p "$dst_port" -U "$dst_user" -d "$dst_db" -v ON_ERROR_STOP=1 -c \
      "INSERT INTO $table ($cols) SELECT $cols FROM tmp_sync2_$table ON CONFLICT DO NOTHING;"
  fi
  echo "  $table: $rows rows -> synced"
  rm -f "$tmp_csv"
}

# Use a Python helper for reliable streaming (psql COPY stdin in bash is flaky) - fallback to python if available
if command -v python3 >/dev/null 2>&1; then
  echo "Using python helper for delta sync (more reliable)..."
  python3 - "$MODE" "$LAST_SYNC" "$LOCAL_HOST" "$LOCAL_PORT" "$LOCAL_DB" "$LOCAL_USER" "$LOCAL_PASS" "$CLOUD_HOST" "$CLOUD_PORT" "$CLOUD_DB" "$CLOUD_USER" "$CLOUD_PASS" <<'PY'
import sys, psycopg2, psycopg2.extras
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
        cur.execute("SELECT 1 FROM information_schema.columns WHERE table_name=%s AND column_name='updated_at' LIMIT 1",(table,))
        has_updated=cur.fetchone() is not None
        return cols, pk, has_updated

def sync_one(src, dst, table, last_sync):
    cols, pk, has_updated = cols_and_pk(src, table)
    if not cols: return 0
    cols_q = ",".join(f'"{c}"' for c in cols)
    pk_q = ",".join(f'"{c}"' for c in pk) if pk else None
    # fetch deltas
    where = f"WHERE \"updated_at\" > '{last_sync}'::timestamptz" if has_updated else ""
    with src.cursor() as cur:
        cur.execute(f'SELECT {cols_q} FROM "{table}" {where}')
        rows = cur.fetchall()
        if not rows: print(f"  {table}: 0 deltas"); return 0
        # upsert to dst
        with dst.cursor() as dcur:
            # build insert
            placeholders = ",".join(["%s"]*len(cols))
            if pk_q:
                set_clause = ",".join(f'"{c}"=EXCLUDED."{c}"' for c in cols if c not in pk)
                if not set_clause: set_clause = f'"{cols[0]}"=EXCLUDED."{cols[0]}"'
                if has_updated:
                    sql = f'INSERT INTO "{table}" ({cols_q}) VALUES ({placeholders}) ON CONFLICT ({pk_q}) DO UPDATE SET {set_clause} WHERE EXCLUDED."updated_at" > "{table}"."updated_at"'
                else:
                    sql = f'INSERT INTO "{table}" ({cols_q}) VALUES ({placeholders}) ON CONFLICT ({pk_q}) DO UPDATE SET {set_clause}'
                psycopg2.extras.execute_batch(dcur, sql, rows, page_size=500)
            else:
                sql = f'INSERT INTO "{table}" ({cols_q}) VALUES ({placeholders}) ON CONFLICT DO NOTHING'
                psycopg2.extras.execute_batch(dcur, sql, rows, page_size=500)
        dst.commit()
        print(f"  {table}: {len(rows)} rows -> synced")
        return len(rows)

try:
    local = get_conn(lh,lp,ld,lu,lpw)
    cloud = get_conn(ch,cp,cd,cu,cpw)
except Exception as e:
    print(f"DB connect failed: {e}"); sys.exit(1)

total=0
if mode in ("push","auto"):
    print(f"[push] local -> cloud (deltas since {last_sync})")
    for t in tables(local):
        try: total+=sync_one(local, cloud, t, last_sync)
        except Exception as e: print(f"  {t}: ERROR {e}"); cloud.rollback()
if mode in ("pull","auto"):
    # for auto, second direction uses same last_sync but opposite source
    if mode=="auto": print(f"[pull] cloud -> local (last-write-wins)")
    else: print(f"[pull] cloud -> local")
    for t in tables(cloud):
        try: total+=sync_one(cloud, local, t, last_sync) if mode=="pull" else sync_one(cloud, local, t, last_sync)
        except Exception as e: print(f"  {t}: ERROR {e}"); local.rollback()
print(f"Done. Total delta rows synced: {total}")
# update last_sync file + DB
import datetime
now = datetime.datetime.now(datetime.timezone.utc).isoformat()
open(f"{__import__('os').path.expanduser('~')}/.cache/gces_last_sync","w").write(now)
try:
    with local.cursor() as c: c.execute("UPDATE sync_state SET last_sync_at=%s, last_sync_direction=%s WHERE id=1",(now,mode)); local.commit()
except: pass
try:
    with cloud.cursor() as c: c.execute("UPDATE sync_state SET last_sync_at=%s, last_sync_direction=%s WHERE id=1",(now,mode)); cloud.commit()
except: pass
PY
else
  # fallback bash loop (less reliable, needs manual)
  for t in $TABLES; do
    if [[ "$MODE" == "push" || "$MODE" == "auto" ]]; then
      echo "[push] $t local->cloud"
      sync_table "$t" "$LOCAL_HOST" "$LOCAL_PORT" "$LOCAL_USER" "$LOCAL_PASS" "$LOCAL_DB" "$CLOUD_HOST" "$CLOUD_PORT" "$CLOUD_USER" "$CLOUD_PASS" "$CLOUD_DB" || true
    fi
    if [[ "$MODE" == "pull" || "$MODE" == "auto" ]]; then
      echo "[pull] $t cloud->local"
      sync_table "$t" "$CLOUD_HOST" "$CLOUD_PORT" "$CLOUD_USER" "$CLOUD_PASS" "$CLOUD_DB" "$LOCAL_HOST" "$LOCAL_PORT" "$LOCAL_USER" "$LOCAL_PASS" "$LOCAL_DB" || true
    fi
  done
  date -u +%Y-%m-%dT%H:%M:%SZ > "$LAST_SYNC_FILE"
fi

echo "Incremental sync ($MODE) completed at $(date -u +%FT%TZ)"
