# Driftmiljo i AWS - steg for steg

Den har guiden tar AliBooks fran "fungerar lokalt" till en driftmiljo som far
ta emot riktig bokforingsdata. Hela infrastrukturen finns som kod i
`infra/aws/alibooks-prod.yaml` (CloudFormation). Inget skapas forran du sjalv
kor skriptet med `EXECUTE=true`.

`npm run check:aws-infra` (ingar i release gate) stoppar en mall dar
nagot av skydden nedan har tagits bort.

## Vad mallen skapar

| Del | Val | Varfor |
| --- | --- | --- |
| Region | eu-north-1 (Stockholm) | Data stannar i Sverige/EU |
| Natverk | Eget VPC, databasen i privata subnat utan internetvag | RDS kan inte nas utifran |
| EC2 | Ubuntu 24.04, t3.small, Elastic IP, krypterad disk, IMDSv2, terminationsskydd | Kor Docker Compose (Nginx + backend) |
| Adminatkomst | AWS Systems Manager Session Manager | Ingen SSH-port oppen, inga SSH-nycklar att tappa |
| Portar | Bara 80 (omdirigering) och 443 | Backend 3000 och databas 5432 ar stangda utat |
| RDS | PostgreSQL 16, krypterad, ej publik, raderingsskydd, TLS kravs | Samma major som CI och integrationstester |
| Losenord | Admin-losenordet skapas och roteras av RDS i Secrets Manager | Inget losenord i mall eller kommandohistorik |
| Kort backup | RDS point-in-time restore 35 dagar + AWS Backup varje natt (35 dagar) | Aterstall till valfri sekund senaste 5 veckorna |
| Arkiv | AWS Backup manadskopia i 8 ar + S3-bucket med Object Lock 8 ar | BFL: 7 ar efter rakenskapsarets slut |
| Larm | E-post vid hardvarufel (auto-recover), hog CPU, lite disk, misslyckad backup | Du far veta innan det blir ett problem |
| Kostnad | Budgetlarm vid 80 % och prognos over 100 % | Inga overraskningar |

Ungefarlig kostnad med standardvalen: cirka 35-50 USD/manad (EC2 t3.small,
RDS db.t4g.micro, lagring, backup). Multi-AZ fordubblar ungefar databaskostnaden.
Kontrollera aktuella priser i AWS Pricing Calculator innan du kor.

## 0. Forberedelser (en gang)

1. AWS-konto med **MFA pa root-anvandaren**. Anvand inte root for vardagsarbete.
2. Skapa en adminanvandare i IAM Identity Center med MFA. Skriptet vagrar att
   kora som root.
3. Ett domannamn, t.ex. `books.dittforetag.se`, dar du kan skapa en A-post.
4. Bestam e-postadress for larm.

## 1. Skapa infrastrukturen

Oppna **AWS CloudShell** i regionen eu-north-1 (AWS CLI finns redan dar):

```bash
git clone https://github.com/ali456663/alibooks.git
cd alibooks
ALERT_EMAIL=din@epost.se sh infra/aws/deploy-stack.sh
```

Det skapar bara en *change set*. Granska den i CloudFormation-konsolen
(stack `alibooks-prod`, fliken Change sets). Nar allt ser ratt ut:

```bash
ALERT_EMAIL=din@epost.se EXECUTE=true sh infra/aws/deploy-stack.sh
```

Skapandet tar 15-25 minuter (RDS ar langsammast). Skriptet slar pa
terminationsskydd for stacken och skriver ut:

- `PublicIp` - Elastic IP for din A-post
- `InstanceId` - for Session Manager
- `DbEndpoint` och `DbName` - till `SPRING_DATASOURCE_URL`
- `DbAdminSecretArn` - adminlosenordet
- `BackupBucket` - mal for verifierade backup-paket

**Bekrafta prenumerationen** i mejlet fran AWS Notifications, annars kommer
inga larm fram.

## 2. DNS

Skapa en A-post: `books.dittforetag.se -> PublicIp`. Vanta tills
`dig +short books.dittforetag.se` visar ratt adress.

## 3. Logga in pa servern

Fran CloudShell:

```bash
aws ssm start-session --target <InstanceId>
sudo -iu ubuntu
cat /opt/alibooks/BOOTSTRAP_DONE   # ska finnas
docker version && psql --version && node --version
```

Om filen saknas har uppstarten inte blivit klar; se
`sudo tail -n 100 /var/log/cloud-init-output.log`.

## 4. Databasroller och schema

Hamta adminlosenordet i **CloudShell** (inte pa servern; EC2-rollen far
medvetet inte lasa det):

```bash
aws secretsmanager get-secret-value --secret-id <DbAdminSecretArn> \
  --query SecretString --output text
```

I Session Manager-sessionen, anslut med verifierad TLS. Ange losenordet vid
prompten, inte pa kommandoraden:

```bash
psql "host=<DbEndpoint> dbname=cloudshop user=alibooks_admin sslmode=verify-full sslrootcert=/opt/alibooks/certs/global-bundle.pem"
```

Skapa sedan en separat migrationsagare och en appanvandare enligt
[schema-bootstrap-runbook.md](schema-bootstrap-runbook.md) (avsnittet
"Separat databasroll for appen"). Satt losenord med `\password` sa att de
inte hamnar i historiken. Importera schema och kor
`db/migrations/001_startup_schema_patch.sql` som migrationsagaren, aldrig som
`alibooks_app`.

## 5. TLS-certifikat

Innan appen startas ar port 80 ledig, sa certbot kan kora standalone:

```bash
sudo certbot certonly --standalone -d books.dittforetag.se \
  -m din@epost.se --agree-tos --no-eff-email
```

Fornyelse maste stanna Nginx en kort stund. Lagg in hooks en gang:

```bash
sudo tee /etc/letsencrypt/renewal-hooks/pre/alibooks-stop.sh >/dev/null <<'HOOK'
#!/bin/sh
cd /opt/alibooks/app && docker compose -p alibooks -f docker-compose.prod.yml stop frontend
HOOK
sudo tee /etc/letsencrypt/renewal-hooks/post/alibooks-start.sh >/dev/null <<'HOOK'
#!/bin/sh
cd /opt/alibooks/app && docker compose -p alibooks -f docker-compose.prod.yml start frontend
HOOK
sudo chmod 755 /etc/letsencrypt/renewal-hooks/pre/alibooks-stop.sh /etc/letsencrypt/renewal-hooks/post/alibooks-start.sh
sudo certbot renew --dry-run
```

## 6. Appen

```bash
cd /opt/alibooks
git clone https://github.com/ali456663/alibooks.git app
cd app
cp .env.production.example .env
chmod 600 .env
node scripts/generate-jwt-secret.mjs
node scripts/generate-mfa-encryption-key.mjs
nano .env
```

Fyll i enligt [miljovariabler-go-live.md](miljovariabler-go-live.md). Viktigt:

- `IMAGE_TAG` = en fast tagg fran Dockerhub-releasen, inte `latest`
- `SPRING_DATASOURCE_URL=jdbc:postgresql://<DbEndpoint>:5432/cloudshop?sslmode=verify-full&sslrootcert=/run/certs/rds-ca-bundle.pem`
- `SPRING_DATASOURCE_USERNAME=alibooks_app`
- `RDS_CA_CERT_HOST_PATH=/opt/alibooks/certs/global-bundle.pem`
- `TLS_CERT_HOST_PATH` och `TLS_KEY_HOST_PATH` under `/etc/letsencrypt/live/<doman>/`
- `APP_AUTH_REQUIRE_MFA=true`, `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`, `APP_SCHEMA_PATCH_ENABLED=false`

Kontrollera innan start:

```bash
cd frontend && npm ci --ignore-scripts && npm run check:prod -- --env-file ../.env --strict && cd ..
```

## 7. Forsta start och agarkonto

```bash
ALLOW_UNVERIFIED_BOOTSTRAP=true FRONTEND_URL=https://books.dittforetag.se \
  BACKEND_URL=https://books.dittforetag.se/api sh ./scripts/ec2-deploy.sh
```

Registrera agarkontot med bootstrap-nyckeln och aktivera MFA direkt. Kor
sedan deployen igen med `ALIBOOKS_AUTH_TOKEN` satt (utan att vardet hamnar i
historiken) och utan `ALLOW_UNVERIFIED_BOOTSTRAP`. Det ar forst den korningen
som raknas som bevis. Se [dockerhub-release.md](dockerhub-release.md).

## 8. Backup och restore-ovning

- RDS point-in-time och AWS Backup gar automatiskt.
- Verifierat paket (databas + kvittofiler) enligt
  [backup-restore-runbook.md](backup-restore-runbook.md), med stoppad backend:

```bash
npm run backup:production -- alibooks-backend-1 /opt/alibooks/backups/$(date +%F) --writers-stopped
aws s3 cp --recursive /opt/alibooks/backups/$(date +%F) s3://<BackupBucket>/bundles/$(date +%F)/
```

Bucketen har Object Lock: varje uppladdad version ligger kvar i 8 ar och kan
inte raderas av servern.

**Restore-ovning** (kravs fore riktig data): aterstall en RDS-snapshot till en
ny instans (`alibooks-restore-test`), starta backend mot den och kontrollera
`/api/system/status`. Radera ovningsinstansen efterat. Dokumentera i
[externa-go-live-bevis.md](externa-go-live-bevis.md).

## 9. Kvar innan riktig bokforingsdata

- [ ] Sju rena nattkontroller i rad (`/api/health` -> moneyModel
      `productionBookkeepingReady=true`).
- [ ] Restore-ovning genomford och dokumenterad.
- [ ] Skriftligt besked fran redovisningskonsult: konto 3740, avrundning
      HALF_UP per deklarationsruta, faktura-moms HALF_UP en gang per faktura.
- [ ] Nar retentionstiderna ar slutgiltiga: overvag `ENABLE_BACKUP_VAULT_LOCK=true`.
      Efter 3 dagar kan lasningen aldrig tas bort, inte ens av root.

## Uppdateringar och underhall

- **Ny appversion:** satt ny `IMAGE_TAG` i `.env` och kor `ec2-deploy.sh`.
- **OS-patchar:** `unattended-upgrades` installerar sakerhetsuppdateringar
  automatiskt. Starta om servern vid kernelpatchar i ett lugnt fonster.
- **PostgreSQL minor:** RDS uppgraderar automatiskt sondagar 03:00 UTC. Hoj
  `DB_ENGINE_VERSION` till den version som kor innan du kor
  `deploy-stack.sh` igen, annars forsoker CloudFormation nedgradera och
  avbryter.
- **Radera aldrig stacken** med riktig data. Raderingsskydd, snapshot vid
  borttagning och kvarhallna backup-resurser finns som skyddsnat, inte som
  arbetsmetod.
