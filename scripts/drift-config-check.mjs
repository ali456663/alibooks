// Guards the local production setup (docker-compose.drift.yml and its scripts):
// real books must stay private, protected and backed up.
import { readFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const repoRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const read = (file) => readFileSync(path.join(repoRoot, file), "utf8");
const failures = [];
const check = (ok, message) => { if (!ok) failures.push(message); };

const compose = read("docker-compose.drift.yml");
const start = read("scripts/drift-start.sh");
const backup = read("scripts/drift-backup.sh");
const gitignore = read(".gitignore").split(/\r?\n/).map((line) => line.trim());

check(/^name:\s*alibooks-drift\s*$/m.test(compose), "the drift stack must have its own project name (alibooks-drift).");
check(/books_db:\/var\/lib\/postgresql\/data/.test(compose), "the database must use its own volume books_db.");

const ports = [...compose.matchAll(/^\s*-\s*"([^"]+)"\s*$/gm)].map((match) => match[1]).filter((value) => /:\d+$/.test(value) && /^\S+:\d+:\d+$|^\d+:\d+$/.test(value));
check(ports.length > 0, "the backend and frontend ports must be published.");
for (const port of ports) {
  check(port.startsWith("127.0.0.1:"), `port ${port} must be bound to 127.0.0.1 only.`);
}
check(!ports.some((port) => port.endsWith(":5432")), "the database port must never be published.");

const required = {
  APP_ENV: "local",
  APP_AUTH_REQUIRE_MFA: "true",
  APP_TEST_DATA_RESET_ENABLED: "false",
  APP_BANK_RECONCILIATION_RESET_ENABLED: "false",
  APP_CORS_LOCAL_DEV_ENABLED: "false",
  APP_DEMO_PRODUCTS_SEED_ENABLED: "false",
  APP_MONEY_MIGRATION_VERIFY_ON_STARTUP: "true",
};
for (const [key, value] of Object.entries(required)) {
  check(new RegExp(`^\\s*-\\s*${key}=${value}\\s*$`, "m").test(compose), `${key} must be ${value}.`);
}
check(/^\s*-\s*APP_MONEY_MIGRATION_FULL_CHECK_CRON=\S/m.test(compose), "a scheduled full money check must be configured.");
for (const secret of ["ALIBOOKS_DB_PASSWORD", "JWT_SECRET", "APP_AUTH_REGISTRATION_BOOTSTRAP_KEY", "APP_AUTH_MFA_ENCRYPTION_KEY"]) {
  check(new RegExp(`\\$\\{${secret}:\\?`).test(compose), `${secret} must be required, with no default value.`);
  check(start.includes(`${secret}=$(secret `), `drift-start.sh must generate ${secret} randomly.`);
}
check(start.indexOf("sh scripts/drift-backup.sh") > 0
  && start.indexOf("sh scripts/drift-backup.sh") < start.indexOf("$COMPOSE up -d --build"),
  "drift-start.sh must back up the books before starting a new version.");
check(start.includes("umask 077"), "drift-start.sh must create .env.drift readable by the owner only.");
check(gitignore.includes(".env.*"), ".gitignore must exclude .env.drift (.env.*).");

check(backup.includes("--writers-stopped"), "drift-backup.sh must stop writers before the backup.");
check(/trap restart_app EXIT/.test(backup), "drift-backup.sh must restart the app even when a step fails.");
const evidenceAt = backup.indexOf("VALUES ('backup-restore-v1'");
const manifestAt = backup.indexOf('[ ! -f "$TARGET/verified-manifest.json" ]');
check(evidenceAt > manifestAt && manifestAt > 0, "restore evidence may only be recorded after verified-manifest.json exists.");
check(/--cipher-algo AES256/.test(backup), "the off-site copy must be AES-256 encrypted.");
check(/-d "\$ARCHIVE"/.test(backup), "the off-site copy must be decrypted once to prove it can be read.");
check(!/\brm\s+-r?f?\s+[^\n]*BACKUP_DIR/.test(backup), "drift-backup.sh must never delete old backups (7-year retention).");
check(!/down\s+-v/.test(start + backup), "drift scripts must never remove the database volume.");

if (failures.length > 0) {
  for (const failure of failures) console.error(`Drift config check failed: ${failure}`);
  process.exit(1);
}
console.log("Drift config check passed.");
