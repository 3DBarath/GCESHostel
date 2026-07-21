#!/usr/bin/env bash
set -e

# Script to sync Local PostgreSQL data back to Supabase Cloud DB (Backup)

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

# Prioritize app.env in script directory, then fallbacks
if [ -f "$SCRIPT_DIR/app.env" ]; then
    ENV_FILE="$SCRIPT_DIR/app.env"
elif [ -f "$SCRIPT_DIR/.env" ]; then
    ENV_FILE="$SCRIPT_DIR/.env"
elif [ -f "$PROJECT_ROOT/app.env" ]; then
    ENV_FILE="$PROJECT_ROOT/app.env"
elif [ -f "$PROJECT_ROOT/server/.env" ]; then
    ENV_FILE="$PROJECT_ROOT/server/.env"
else
    ENV_FILE="$SCRIPT_DIR/app.env"
fi

echo "========================================="
echo "GCES Hostel: Syncing Local DB -> Cloud DB"
echo "========================================="

if [ ! -f "$ENV_FILE" ]; then
    echo "ERROR: Environment file $ENV_FILE not found!"
    echo "Please create app.env in $SCRIPT_DIR/ with your database credentials."
    exit 1
fi

echo "Loading configuration from $ENV_FILE..."

# Read values from app.env
DB_URL_VAL=$(grep -E '^DB_URL=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'")
DB_USER_VAL=$(grep -E '^DB_USERNAME=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'")
DB_PASS_VAL=$(grep -E '^DB_PASSWORD=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'")

C_URL_VAL=$(grep -E '^CLOUD_DB_URL=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'")
C_USER_VAL=$(grep -E '^CLOUD_DB_USERNAME=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'")
C_PASS_VAL=$(grep -E '^CLOUD_DB_PASSWORD=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'")

L_USER_VAL=$(grep -E '^LOCAL_DB_USERNAME=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)
L_PASS_VAL=$(grep -E '^LOCAL_DB_PASSWORD=' "$ENV_FILE" | cut -d'=' -f2- | tr -d '"' | tr -d "'" || true)

# Smart inference for cloud credentials
CLOUD_PASS="${C_PASS_VAL:-$DB_PASS_VAL}"
CLOUD_USER="${C_USER_VAL:-$DB_USER_VAL}"

if [ -z "$CLOUD_PASS" ]; then
    echo "ERROR: Could not find database password in $ENV_FILE"
    exit 1
fi

# Set Local DB Target Defaults (using 127.0.0.1 to avoid Ident auth loopback issues)
LOCAL_HOST="127.0.0.1"
LOCAL_PORT="5432"
LOCAL_DB="hosteldb"
LOCAL_USER="${L_USER_VAL:-${DB_USER_VAL:-}}"
LOCAL_PASS="${L_PASS_VAL:-${DB_PASS_VAL:-}}"

if [ -z "$LOCAL_USER" ] || [ -z "$LOCAL_PASS" ]; then
    echo "ERROR: Local database credentials not found. Set DB_USERNAME/DB_PASSWORD or LOCAL_DB_USERNAME/LOCAL_DB_PASSWORD in $ENV_FILE"
    exit 1
fi

# Cloud DB Target Settings
CLOUD_HOST=""
CLOUD_PORT="5432"
CLOUD_DB="postgres"

# Helper to extract host/port from jdbc URL (e.g. jdbc:postgresql://aws-1-ap-southeast-1.pooler.supabase.com:6543/postgres)
TARGET_URL="${C_URL_VAL:-$DB_URL_VAL}"

if [[ "$TARGET_URL" =~ jdbc:postgresql://([^:/]+):?([0-9]*)/([^?]+) ]]; then
    EXTRACTED_HOST="${BASH_REMATCH[1]}"
    EXTRACTED_PORT="${BASH_REMATCH[2]}"
    EXTRACTED_DB="${BASH_REMATCH[3]}"
    
    # If host is not localhost, it is our cloud host
    if [[ "$EXTRACTED_HOST" != "localhost" && "$EXTRACTED_HOST" != "127.0.0.1" ]]; then
        CLOUD_HOST="$EXTRACTED_HOST"
        if [ -n "$EXTRACTED_PORT" ]; then CLOUD_PORT="$EXTRACTED_PORT"; fi
        if [ -n "$EXTRACTED_DB" ]; then CLOUD_DB="$EXTRACTED_DB"; fi
    fi
fi

# Fallback to direct supabase hostname if host wasn't in URL
if [ -z "$CLOUD_HOST" ]; then
    if [[ "$CLOUD_USER" =~ postgres\.(.+) ]]; then
        PROJECT_REF="${BASH_REMATCH[1]}"
        CLOUD_HOST="db.${PROJECT_REF}.supabase.co"
    fi
fi

if [ -z "$CLOUD_HOST" ]; then
    echo "ERROR: Unable to resolve Cloud DB host from $ENV_FILE"
    exit 1
fi

echo "Local Target : $LOCAL_HOST:$LOCAL_PORT/$LOCAL_DB (User: $LOCAL_USER)"
echo "Cloud Target : $CLOUD_HOST:$CLOUD_PORT/$CLOUD_DB (User: $CLOUD_USER)"

DUMP_FILE="$PROJECT_ROOT/local_sync_backup.sql"

echo "[1/3] Exporting dump from local database..."
PGPASSWORD="$LOCAL_PASS" pg_dump \
    -h "$LOCAL_HOST" \
    -p "$LOCAL_PORT" \
    -U "$LOCAL_USER" \
    -d "$LOCAL_DB" \
    --no-owner \
    --no-privileges \
    --clean \
    --if-exists \
    -F p \
    -f "$DUMP_FILE"

echo "[2/3] Restoring backup snapshot into Cloud DB..."
PGPASSWORD="$CLOUD_PASS" psql \
    -h "$CLOUD_HOST" \
    -p "$CLOUD_PORT" \
    -U "$CLOUD_USER" \
    -d "$CLOUD_DB" \
    -f "$DUMP_FILE"

echo "[3/3] Cleaning up temporary dump file..."
rm -f "$DUMP_FILE"

echo "========================================="
echo "Cloud Backup Sync Completed Successfully!"
echo "========================================="
