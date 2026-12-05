#!/bin/sh
# Start AliBooks for real bookkeeping on this computer (Git Bash on Windows, or macOS/Linux).
# First run creates .env.drift with random secrets and the data folders.
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
ENV_FILE=".env.drift"
COMPOSE="docker compose -f docker-compose.drift.yml --env-file $ENV_FILE"

if ! docker info >/dev/null 2>&1; then
  echo "Docker is not running. Start Docker Desktop and try again."
  exit 1
fi
if ! command -v node >/dev/null 2>&1; then
  echo "Node.js is required (used for secrets and verified backups)."
  exit 1
fi

# Docker Desktop on Windows needs C:/... paths; Git Bash gives /c/...
host_path() {
  if command -v cygpath >/dev/null 2>&1; then cygpath -m "$1"; else printf '%s\n' "$1"; fi
}

FIRST_RUN=false
if [ ! -f "$ENV_FILE" ]; then
  FIRST_RUN=true
  DATA_DIR="${ALIBOOKS_DATA_DIR:-$HOME/AliBooks-data}"
  mkdir -p "$DATA_DIR/uploads/receipts" "$DATA_DIR/backups"
  secret() { node -e "process.stdout.write(require('crypto').randomBytes(Number(process.argv[1])).toString(process.argv[2]))" "$1" "$2"; }
  umask 077
  {
    echo "# AliBooks local production settings. Never commit or share this file."
    echo "ALIBOOKS_DATA_DIR=$(host_path "$DATA_DIR")"
    echo "ALIBOOKS_UPLOADS_DIR=$(host_path "$DATA_DIR/uploads")"
    echo "ALIBOOKS_BACKUP_DIR=$(host_path "$DATA_DIR/backups")"
    echo "# Second copy of every backup, encrypted: an external disk or a synced cloud folder."
    echo "ALIBOOKS_OFFSITE_DIR="
    echo "ALIBOOKS_BACKUP_PASSPHRASE_FILE=$(host_path "$DATA_DIR/backup-passphrase.txt")"
    echo "ALIBOOKS_DB_PASSWORD=$(secret 24 hex)"
    echo "JWT_SECRET=$(secret 48 base64)"
    echo "APP_AUTH_REGISTRATION_BOOTSTRAP_KEY=$(secret 32 hex)"
    echo "APP_AUTH_MFA_ENCRYPTION_KEY=$(secret 32 base64)"
  } > "$ENV_FILE"
  if [ ! -f "$DATA_DIR/backup-passphrase.txt" ]; then
    secret 30 base64 > "$DATA_DIR/backup-passphrase.txt"
  fi
  echo "Created $ENV_FILE and $DATA_DIR."
  echo "IMPORTANT: copy $DATA_DIR/backup-passphrase.txt into your password manager."
  echo "Without it the encrypted off-site backups cannot be opened."
fi

# A new version can change the database schema: take a verified backup of the
# books first, while the old version is still the one that wrote them.
HEAD_FILE=".drift-last-started"
CURRENT_HEAD="$(git rev-parse HEAD 2>/dev/null || echo unknown)"
if [ "$FIRST_RUN" = "false" ] && [ -f "$HEAD_FILE" ] && [ "$(cat "$HEAD_FILE")" != "$CURRENT_HEAD" ] \
  && [ -n "$($COMPOSE ps -q db 2>/dev/null)" ]; then
  echo "New AliBooks version: taking a verified backup before starting it..."
  sh scripts/drift-backup.sh || {
    echo "The backup failed, so the new version was not started. The old version is still running."
    exit 1
  }
fi

$COMPOSE up -d --build

printf "Waiting for the backend"
i=0
until curl -fsS http://127.0.0.1:3000/health >/dev/null 2>&1; do
  i=$((i + 1))
  if [ "$i" -gt 90 ]; then
    echo
    echo "Backend did not become healthy. Logs:"
    $COMPOSE logs --tail 60 backend
    exit 1
  fi
  printf "."
  sleep 2
done
echo
printf '%s\n' "$CURRENT_HEAD" > "$HEAD_FILE"
echo "AliBooks is running: http://localhost:5157"
if [ "$FIRST_RUN" = "true" ]; then
  echo "Create the owner account now and turn on MFA. The one-time registration key is"
  echo "APP_AUTH_REGISTRATION_BOOTSTRAP_KEY in $ENV_FILE."
fi
