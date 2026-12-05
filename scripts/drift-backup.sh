#!/bin/sh
# Verified backup of the local AliBooks books (database + receipts).
#
# 1. Stops the app (database stays up) so the copy is consistent.
# 2. Runs scripts/backup-local-bundle.mjs: dump, restore into an isolated
#    PostgreSQL container, compare every table and receipt hash.
# 3. Only on success: records the restore evidence in the ledger
#    (backup-restore-v1), which the ore cutover requires.
# 4. Writes an AES-256 encrypted copy to ALIBOOKS_OFFSITE_DIR if set.
# 5. Starts the app again, also when a step failed.
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
ENV_FILE=".env.drift"
COMPOSE="docker compose -f docker-compose.drift.yml --env-file $ENV_FILE"

if [ ! -f "$ENV_FILE" ]; then
  echo "Missing $ENV_FILE. Run scripts/drift-start.sh first."
  exit 1
fi
env_value() { grep -E "^$1=" "$ENV_FILE" | tail -n 1 | cut -d= -f2-; }
# Back from C:/... to a path Git Bash tools understand.
local_path() {
  if [ -n "$1" ] && command -v cygpath >/dev/null 2>&1; then cygpath -u "$1"; else printf '%s\n' "$1"; fi
}

UPLOADS_DIR="$(local_path "$(env_value ALIBOOKS_UPLOADS_DIR)")"
BACKUP_DIR="$(local_path "$(env_value ALIBOOKS_BACKUP_DIR)")"
OFFSITE_DIR="$(local_path "$(env_value ALIBOOKS_OFFSITE_DIR)")"
PASSPHRASE_FILE="$(local_path "$(env_value ALIBOOKS_BACKUP_PASSPHRASE_FILE)")"

# Check the off-site prerequisites before stopping anything.
if [ -n "$OFFSITE_DIR" ]; then
  if [ ! -s "$PASSPHRASE_FILE" ]; then
    echo "BACKUP NOT STARTED: passphrase file $PASSPHRASE_FILE is missing."
    exit 1
  fi
  if ! command -v gpg >/dev/null 2>&1; then
    echo "BACKUP NOT STARTED: gpg is missing (it ships with Git for Windows)."
    exit 1
  fi
fi

DB_ID="$($COMPOSE ps -q db)"
if [ -z "$DB_ID" ]; then
  echo "The AliBooks database container is not running. Run scripts/drift-start.sh first."
  exit 1
fi
DB_CONTAINER="$(docker inspect --format '{{.Name}}' "$DB_ID" | sed 's#^/##')"

NAME="alibooks-$(date +%Y-%m-%d_%H%M%S)"
TARGET="$BACKUP_DIR/$NAME"
mkdir -p "$BACKUP_DIR" "$UPLOADS_DIR/receipts"

restart_app() {
  $COMPOSE start backend frontend >/dev/null 2>&1 || echo "WARNING: could not restart the app; run scripts/drift-start.sh"
}
trap restart_app EXIT

echo "Stopping the app for a consistent copy..."
$COMPOSE stop backend frontend >/dev/null

echo "Creating and verifying $TARGET ..."
node scripts/backup-local-bundle.mjs "$DB_CONTAINER" "$UPLOADS_DIR/receipts" "$TARGET" --writers-stopped >"$TARGET.log" 2>&1 || {
  cat "$TARGET.log"
  echo "BACKUP FAILED: no restore evidence recorded. Fix the cause before entering more data."
  exit 1
}
if [ ! -f "$TARGET/verified-manifest.json" ]; then
  echo "BACKUP FAILED: verified-manifest.json is missing."
  exit 1
fi
mv "$TARGET.log" "$TARGET/backup.log"

docker exec -i "$DB_CONTAINER" psql -X -q -v ON_ERROR_STOP=1 -U cloudshop -d cloudshop <<'SQL'
INSERT INTO money_migration_ledger (migration_key, source_unit, target_unit)
VALUES ('backup-restore-v1', 'verified-bundle', 'verified-restore')
ON CONFLICT (migration_key) DO UPDATE SET source_unit = EXCLUDED.source_unit,
  target_unit = EXCLUDED.target_unit, applied_at = CURRENT_TIMESTAMP;
SQL
echo "Verified backup: $TARGET (restore evidence recorded)"

if [ -n "$OFFSITE_DIR" ]; then
  mkdir -p "$OFFSITE_DIR"
  ARCHIVE="$OFFSITE_DIR/$NAME.tar.gpg"
  tar -C "$BACKUP_DIR" -cf - "$NAME" \
    | gpg --batch --yes --pinentry-mode loopback --passphrase-file "$PASSPHRASE_FILE" \
        --symmetric --cipher-algo AES256 -o "$ARCHIVE"
  # Prove the copy can be decrypted and read before calling it done.
  gpg --batch --quiet --pinentry-mode loopback --passphrase-file "$PASSPHRASE_FILE" -d "$ARCHIVE" \
    | tar -tf - | grep -q "$NAME/verified-manifest.json" || {
      echo "OFF-SITE COPY FAILED: $ARCHIVE could not be decrypted and read back."
      exit 1
    }
  echo "Encrypted off-site copy: $ARCHIVE (decryption verified)"
else
  echo "NOTE: ALIBOOKS_OFFSITE_DIR is empty in $ENV_FILE; there is no second copy outside this computer."
fi
