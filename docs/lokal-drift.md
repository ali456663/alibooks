# Lokal drift: riktig bokforing pa din egen dator

AliBooks kan koras for riktig bokforing pa din egen dator utan
molnkostnad. Den har guiden ar for det laget. Utvecklingsmiljon
(`docker-compose.yml`) och den riktiga bokforingen (`docker-compose.drift.yml`)
ar helt separata: eget projektnamn, egen databasvolym och ingen oppen
databasport, sa att utvecklingsarbete aldrig kan rora de riktiga bockerna.

## Vad du behover

- Docker Desktop (startat).
- Git for Windows (ger Git Bash, `tar` och `gpg`).
- Node.js 20 eller senare.
- En extern disk eller en synkad molnmapp (OneDrive, Google Drive, Dropbox)
  for den andra kopian av varje backup.

## 1. Starta forsta gangen

Oppna Git Bash i AliBooks-mappen och kor:

```bash
sh scripts/drift-start.sh
```

Forsta gangen skapas:

- `.env.drift` i AliBooks-mappen med slumpade hemligheter (databaslosenord,
  JWT-nyckel, registreringsnyckel, MFA-nyckel). Filen ar ignorerad av git.
  Dela den aldrig.
- `~/AliBooks-data` med `uploads/receipts` (kvitton), `backups` och
  `backup-passphrase.txt`.

Spara `backup-passphrase.txt` i din losenordshanterare direkt. Utan den gar de
krypterade backuperna inte att oppna.

Vill du ha datamappen nagon annanstans, kor forsta gangen med
`ALIBOOKS_DATA_DIR=/d/AliBooks-data sh scripts/drift-start.sh`.

## 2. Skapa agarkontot och sla pa MFA

1. Oppna http://localhost:5157.
2. Registrera agarkontot. Registreringsnyckeln ar vardet
   `APP_AUTH_REGISTRATION_BOOTSTRAP_KEY` i `.env.drift`.
3. Sla pa MFA (tvastegsverifiering) med en autentiseringsapp. MFA ar
   obligatoriskt i det har laget.

## 3. Daglig anvandning

- Starta: `sh scripts/drift-start.sh` (eller bara starta Docker Desktop;
  tjansterna startar om av sig sjalva).
- Appen lyssnar bara pa `127.0.0.1`. Ingen annan dator i natverket kommer at den.
- En full pengakontroll kors vid start och sedan varje timme medan datorn ar pa.

## 4. Backup

### Stall in den andra kopian

Oppna `.env.drift` och fyll i `ALIBOOKS_OFFSITE_DIR`, till exempel:

```text
ALIBOOKS_OFFSITE_DIR=C:/Users/<namn>/OneDrive/AliBooks-backup
```

### Kor en backup

```bash
sh scripts/drift-backup.sh
```

Skriptet:

1. Stoppar appen en kort stund (databasen fortsatter) sa att kopian blir konsekvent.
2. Gor en dump av databasen och kopierar alla kvitton.
3. Aterlaser dumpen i en isolerad PostgreSQL-container och jamfor varje tabell
   och varje kvittos hash. Forst nar allt stammer skrivs `verified-manifest.json`.
4. Registrerar restore-beviset (`backup-restore-v1`) i databasen. Det kravs
   for att pengakontrollen ska visa att bockerna ar redo for produktion.
5. Krypterar en kopia med AES-256 till `ALIBOOKS_OFFSITE_DIR` och kontrollerar
   att den gar att dekryptera.
6. Startar appen igen, aven om ett steg misslyckades.

Om skriptet skriver `BACKUP FAILED` ska du inte mata in mer data forran
orsaken ar atgardad.

### Schemalagg backup varje dag (Windows)

Kor en gang i PowerShell fran AliBooks-mappen:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\drift-schedule-backup.ps1 -Time 17:00
```

Om datorn ar avstangd vid den tiden kors backupen nasta gang datorn ar pa.
Logg: `logs\drift-backup.log`.

### Arkivering

Gamla backuper raderas aldrig automatiskt. Bokforingslagen kraver att
rakenskapsinformation sparas i sju ar. Rensa bara manuellt och behall minst
en backup per rakenskapsar.

### Aterstalla fran en krypterad kopia

```bash
gpg --batch --pinentry-mode loopback --passphrase-file ~/AliBooks-data/backup-passphrase.txt \
  -d alibooks-AAAA-MM-DD_HHMMSS.tar.gpg | tar -xf -
```

Mappen innehaller `verified-manifest.json`, databasdumpen och kvittona. Se
`docs/backup-restore-runbook.md` for aterlasning.

## 5. Nar ar bockerna redo for produktion?

Pengakontrollen (Installningar / systemstatus) visar `productionBookkeepingReady`
forst nar allt nedan ar uppfyllt:

- Sju dagar i rad med fullstandig pengakontroll utan avvikelser (rakna dagar
  som datorn varit pa). Nar det har natts en gang lases overgangen permanent
  (`minor-authoritative-cutover-v1`), sa en ledig vecka senare bryter den inte.
- Minst en verifierad backup (restore-bevis fran `drift-backup.sh`).
- Senaste pengakontrollen ar farsk och utan avvikelser.

## 6. Uppdatera AliBooks

```bash
sh scripts/drift-backup.sh
git pull
sh scripts/drift-start.sh
```

`drift-start.sh` tar sjalv en verifierad backup innan en ny version startas,
och startar inte den nya versionen om backupen misslyckas. Ta alltid en backup
fore en uppdatering. Databasvolymen (`alibooks-drift_books_db`)
och datamappen ror aldrig av en uppdatering. Kor aldrig
`docker compose -f docker-compose.drift.yml down -v`: `-v` raderar bockerna.

## 7. Kvar att bekrafta med redovisningskonsult

Systemet ar byggt och testat for det har, men en redovisningskonsult bor
skriftligen bekrafta:

- Konto 3740 (Ores- och kronutjamning) for oresdifferensen i momsavrakningen.
- Avrundning HALF_UP per ruta i momsdeklarationen.
- Fakturamoms avrundas HALF_UP en gang per faktura.

Fardigt underlag att skicka: [underlag-redovisningskonsult.md](underlag-redovisningskonsult.md).

## Begransningar

- Datorn ar en enda punkt for fel. Den krypterade andra kopian ar darfor
  obligatorisk, inte valfri.
- Anvand diskkryptering (BitLocker) pa datorn.
- Appen ar inte natad fran internet. Det ar avsiktligt.
- Momsrapporten tacker inrikes forsaljning (25, 12 och 6 procent) och
  ingaende moms. EU-handel, export, import, momsfri forsaljning och omvand
  skattskyldighet stods inte. Har verksamheten sadana affarer ska de
  hanteras utanfor AliBooks tills vidare.
