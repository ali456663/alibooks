# Plan: fullt orestod i bokforingen

Status 2026-12-04. Mal: alla belopp ska kunna bokforas, rapporteras och
exporteras exakt pa oren. Planen ar uppdelad i steg som var for sig kan
testas och slappas. Inget steg andrar historiska verifikat.

Bakgrund: journalens auktoritativa kolumner `debit` och `credit` var heltal i
SEK fore steg 2 och ar nu `numeric(19,2)`. Kolumnerna `debit_minor` och `credit_minor` ar oreskuggor som triggers
haller lika med legacy * 100. Databasens balansspar raknar redan i oren.
`MoneyMigrationVerifier` stoppar uppstart om ett belopp har oren i en kolumn som
avsiktligt ar hela kronor (revisionslogg, momsdeklarationens rutor). Se [beloppssakerhet](money-safety.md).

## Ordning och skal

Lasvagar migreras fore skrivvagar. Annars skulle en enda verifikation med oren
stoppa de rapporter som annu raknar i hela kronor.

| Steg | Innehall | Klart nar |
| --- | --- | --- |
| 1a | Frontend laser resultat- och balansrapport fran `/v2/...` och visar oren. | Klart pa branch `feat/ore-steg1-rapporter`. |
| 1b | Momsrapport och momsavstamning i frontend via `/v2/vat-report`; grundbok och huvudbok raknar och visar exakta oren. | Klart pa branch `feat/ore-steg1b-moms-grundbok`. |
| 1c | Ovriga rapporter i `AccountingService` (verifikationskontroll, journalintegritet, SIE, redovisningspaket, arkiv, bokslutsforhandsvisning) raknar i `long` oren. | Klart pa branch `feat/ore-steg1c-rapporter` for alla journalbaserade rapporter. Momsrapporten (gammal) och reskontra/bank foljer med steg 3 och 4. |
| 2 | Journalens karna: `debit`/`credit` blir `numeric(19,2)`, `JournalEntry` far orebaserade konstruktorer och verifieraren tillater oren kolumnvis for `journal_entries`. | Klart pa branch `feat/ore-steg2-journalkarna`. En verifikation med oren sparas, balanseras och lases efter restore. |
| 3 | Skrivfloden ett i taget, med tester per flode: kvitton/kostnader, leverantorsfakturor och betalningar, kundfakturor/kredit/betalning/aterbetalning, Stripe, bankimport, manuella verifikat/IB/rattelser, momsavrakning, arsbokslut. | Klart pa branch `feat/ore-steg3-skrivfloden` for alla floden i `AccountingService`. Bankimporten och SIE-importen tar fortfarande hela kronor; de foljer med steg 4. Konto 3740 och avrundningsregeln for momsdeklarationen ska bekraftas av redovisningskonsult. |
| 4 | Affarsdokument och API: belopp i fakturor, kostnader, leverantorsfakturor och betalningar lagras och tas emot i oren; frontendens inmatning tar decimaler. | Paborjat: kostnader (kvitton, `feat/ore-steg4-kostnader`), leverantorsfakturor med betalningar (`feat/ore-steg4-leverantorer`) bankrader, bankimport av kostnader och bankavstamning (`feat/ore-steg4-bankavstamning`) samt kortkop (`feat/ore-steg4-kortkop`) ar klara. Kundfakturor/kredit, kundbetalningar, produkter, SIE-import, agartransaktioner, Stripe-utbetalningar och Stripe-webbforsaljning klara pa `feat/ore-steg4-kundfakturor` (2026-12-05). Steg 4 ar klart i koden. |
| 5 | Overgang: `API_MINOR_UNIT_AUTHORITATIVE`, sju dygns felfria nattkontroller, restore-repetition, uppdaterad dokumentation och granskning av redovisningskonsult. | `API_MINOR_UNIT_AUTHORITATIVE` ar `true` sedan 2026-12-05. Kan inte klarmarkeras forran sju dygn har gatt i produktion, restore ar repeterad och redovisningskonsulten har svarat; `readyForAuthoritativeCutover` ar `false` tills dess. |

## Regler som maste galla i alla steg

- Belopp i oren ar `long`; aldrig `double` eller `float` for pengar.
- Avrundning sker en gang, pa definierat stalle, med `RoundingMode.HALF_UP`
  och dokumenterad orsak.
- Momsdeklarationen redovisas i hela kronor. Skillnaden mellan exakt moms och
  deklarerad moms bokas som oresutjamning i momsavrakningen; kontot (normalt
  3740) bekraftas med redovisningskonsult fore steg 3.
- Rapporter stoppas hellre an visar ett avrundat belopp som exakt.
- Varje steg kor `npm run check:release:full` och databastesterna.

## Steg 1a: vad som andrats

- `frontend/src/lib/report-response.js` validerar `profitMinor` och
  `balanceMinor`: valuta SEK, exponent 2, att radsummor och totaler stammer och
  att differensen ar konsekvent. Kronfalt laggs till for aldre vyer som
  endast visar eller jamfor belopp.
- Rapportsidan visar resultat- och balansrapport med `formatMinorAmount`,
  och CSV-exporten anvander `/v2/.../export`.

## Steg 1b: vad som andrats

- `frontend/src/lib/report-response.js` validerar `vatMinor`: valuta SEK,
  exponent 2, att utgaende moms ar summan av 25, 12 och 6 procent och att
  moms att betala ar utgaende minus ingaende moms.
- Momsrapporten laddas fran `/v2/vat-report` och visas med oren.
- `frontend/src/lib/journal-money.js` kontrollerar journalraderna nar de
  laddas. `debitMinor`/`creditMinor` ar det som galler; `debit`/`credit` i
  kronor harleds fran dem. En rad med saknade, negativa, dubbelsidiga eller
  motsagande belopp stoppar grundboken i stallet for att visas.
- Alla summeringar av journalbelopp i frontend gar via `addMoney`, som raknar
  i hela oren. Darfor haller jamforelser som `debet === kredit` aven nar
  beloppen har oren. Grundbok, huvudbok, momsavstamning och kontroller visar
  beloppen med oren.
- Backend: `GET /journal-entries` laddar verifikatets underlag i samma fraga.
  Tidigare gav listan 500 sa snart ett manuellt verifikat hade underlag,
  eftersom underlaget laddades lat efter att transaktionen stangts.

## Steg 1c: vad som andrats

- Resultat-, balans-, saldobalans- och huvudboksrapporten, verifikations-
  kontrollen, revisionssparet, kontoteckenkontrollen, SIE-exporten och
  SIE-kvittot summerar i `long` oren. I JSON och CSV visas beloppen som kronor
  med tva decimaler (`1250.50`); faltnamnen ar oforandrade. For hela kronor ar
  JSON-vardet detsamma som tidigare, medan CSV nu skriver `1250.00` i stallet
  for `1250`.
- Omvandlingen sker pa ett stalle, `se.cloudshop.money.ReportMoney`. Ingen
  avrundning sker: `BigDecimal.valueOf(oren, 2)`.
- SIE-filen skriver `#TRANS`, `#IB`, `#UB` och `#RES` med exakta oren.
- Kontrollhashar och fingeravtryck (SIE-kvitto, revisionsspar) anvander
  `ReportMoney.text`, som skriver hela kronor som tidigare (`1250`). Kvitton
  som skapats fore andringen gar darfor fortfarande att verifiera.
- Rapporterna stoppas inte langre nar summan overstiger heltalsgransen
  (cirka 2,1 miljarder kronor); summorna ar exakta.
- Redovisningspaketet och bokslutskontrollen visar resultat, balans- och
  saldobalansdifferens och journaldifferens med oren.
- Bokslutsforhandsvisningen visar arsresultatet med oren. Sjalva
  bokslutsverifikatet stoppas med 422 om resultatet har oren, eftersom
  journalen annu bara tar hela kronor (steg 2-3).

Kvar till senare steg:

- Den gamla momsrapporten (`/vat-report`), momskontrollen och momsdelen av
  redovisningspaketet stoppas fortfarande vid oren. De hor ihop med
  momsdeklarationen i hela kronor och oresutjamningen i steg 3.
- Kund- och leverantorsreskontra, bankavstamning och fakturaexport stoppas
  fortfarande vid oren. De bygger pa affarsdokumenten i steg 4. Darfor
  stoppas aven redovisningspaketet och periodlasningen om dessa delar har oren.

## Steg 2: vad som andrats

- `journal_entries.debit` och `credit` ar `numeric(19,2) NOT NULL`. Hela kronor
  omvandlas utan forlust. Migreringen stoppar i stallet for att avrunda om
  nagot belopp skulle ha fler an tva decimaler. Den ar idempotent och
  registreras som `journal-entry-numeric-v1` i `money_migration_ledger`.
- `JournalEntry` har `BigDecimal`-falt. `JournalEntry.ofMinor(...)` skapar en
  rad fran exakta oren; kronbeloppet blir `oren / 100` med tva decimaler, sa
  ingen avrundning kan ske pa vagen till databasen. Konstruktorerna med `int`
  hela kronor finns kvar for dagens bokningsfloden. Negativa belopp nekas
  redan nar raden skapas.
- `GET /journal-entries` visar `debit`/`credit` med tva decimaler (`1250.50`);
  `debitMinor`/`creditMinor` ar oforandrade och fortfarande det som galler i
  frontend.
- Databasens triggrar (oreskugga, beloppssparr, skrivskydd och balans i oren)
  fungerar oforandrat med `numeric`. En verifikation som skiljer ett ore
  mellan debet och kredit nekas av databasen.
- `MoneyMigrationVerifier` tillater oren i journalens tva kolumner men inte i
  de ovriga 30. Den nya kontrollen `schema:journal_entries.numeric` stoppar
  uppstart om typen inte ar `numeric(19,2)`, och en kontrollpunkt fran fore
  migreringen ateranvands inte.
- `scripts/backup-restore-verify.mjs` godkanner journalrader med oren efter
  restore, men bara om de ar exakt lika med oreskuggan.
- Paminnelser (`/reminders`) och radgivarsammanfattningen (`/advisor-summary`)
  laser moms att betala fran den exakta momsrapporten i oren. Tidigare stoppades
  de med 422 sa fort journalen hade oren, och frontend kraschade och laddade om
  sidan i en slinga eftersom felsvaret sparades som lista. Frontend sparar nu
  bara en lista och visar annars serverns felmeddelande.
- Revisionsloggen tar fortfarande hela kronor. Manuella verifikat med underlag
  summeras darfor i oren och stoppas om summan har oren (det gar inte att mata
  in idag; det kommer i steg 3).

### Produktion: migrera med sakerhetskopia

Produktion kor `APP_SCHEMA_PATCH_ENABLED=false` och
`SPRING_JPA_HIBERNATE_DDL_AUTO=validate`, och appens databasanvandare far inte
andra tabeller. Migreringen kors darfor av databasens agare, fore deploy:

1. Ta en sakerhetskopia enligt [backup och restore](backup-restore-runbook.md)
   och spara SHA-256 for filen.
2. Aterlas kopian till en separat databas (`alibooks_restore_...`) och kor
   `db/migrations/001_startup_schema_patch.sql` dar med
   `psql -v ON_ERROR_STOP=1 --single-transaction`.
3. Kontrollera i den databasen att `debit`/`credit` ar `numeric(19,2)`, att
   antal rader och summorna av `debit_minor`/`credit_minor` ar oforandrade och
   att ingen rad har `debit_minor <> debit * 100`.
4. Starta den nya versionen mot den aterlasta databasen med `validate` och
   avstangd schema-patch. Penningkontrollen ska visa `verified=true` och
   `issueCount=0`.
5. Kor samma migreringsfil mot produktion som agare och deploya sedan.

En ny version som startar mot en databas som inte migrerats stoppas av
Hibernate (`wrong column type ... journal_entries`) och av penningkontrollen,
sa den kan inte bokfora mot heltalskolumnerna.

### Verifierat 2026-12-04 (lokal testmiljo, syntetiska data)

- Sakerhetskopia fore migreringen (`pg_dump -Fc`), aterlast till en separat
  databas och migrerad med `psql --single-transaction`: typen blev
  `numeric(19,2)`, 8 rader med summa 155 000 oren fore och efter, 0 avvikelser.
  En andra korning andrade ingenting.
- Samma version mot den omigrerade aterlasningen med `validate` stoppades vid
  uppstart, som avsett.
- Den lokala databasen migrerades vid uppstart; penningkontrollen gjorde en ny
  full kontroll med 0 avvikelser.
- En verifikation med oren (1930 debet 1 250,50; 3041 kredit 1 000,40; 2611
  kredit 250,10) sparades. En verifikation med ett ores obalans nekades av
  databasen. Grundbok, huvudbok, saldobalans, resultatrapport (1 760,40 kr),
  journalintegritet, SIE-exporten, paminnelser och oversikten (moms att betala
  440,10 kr) visade exakta oren.
- Ny sakerhetskopia, aterlast till tom databas och startad med `validate` och
  avstangd schema-patch: verifikationen lastes tillbaka exakt och
  penningkontrollen var gron.

Den gamla momsrapporten (`/vat-report`), momskontrollen och momsbeviset
(`/vat-filing-proof`) stoppas fortfarande med ett tydligt meddelande om
perioden har oren; de hor till momsavrakningen i steg 3.

Kvar till steg 3: bokningsfloden (kvitton, fakturor, betalningar, Stripe, bank,
manuella verifikat, momsavrakning och bokslut) skapar fortfarande rader i hela
kronor. Bokslutsverifikatet stoppas fortfarande om resultatet har oren.

## Steg 3: vad som andrats

Alla 54 stallen i `AccountingService` som skapar journalrader bokfor nu i
`long` oren via `JournalEntry.ofMinor` (hjalpmetoden `book`). Inga
`new JournalEntry(...)` med hela kronor finns kvar i bokforingsfloden.

- Ny klass `money/OreMath`: `roundedRatio` (avrundar en gang till hela oren,
  samma regel som tidigare: halva uppat), `declaredKronor` (exakt belopp till
  hela kronor for momsdeklarationen), `toMinor` (kronor med hogst tva
  decimaler till oren) och `kronorToMinor`.
- Kundfakturor, kreditfakturor, leverantorsfakturor och kvitton/kostnader
  laser dokumentens orebelopp (`*Minor`) och kontrollerar att netto + moms =
  total i oren innan nagot bokas. Rader fran fore orekolumnerna laser hela
  kronor x 100.
- Betalningar och aterbetalningar (faktureringsmetoden) bokas i oren.
  Betalbeloppet i API:t ar fortfarande hela kronor; det andras i steg 4.
- Kontantmetoden: momsen i en delbetalning ar fakturans moms x andelen som
  betalats hittills, avrundad en gang till hela oren, minus det som redan
  bokats. Summan av delarna blir darfor exakt fakturans moms nar fakturan ar
  helt betald. Ett exempel: 333 kr av en faktura pa 1 250 kr (250 kr moms)
  ger 66,60 kr moms och 266,40 kr forsaljning (forut 67 och 266). Sma
  delbetalningar far nu sin moms (1 kr ger 0,20 kr moms) i stallet for noll.
- Stripe-forsaljning: totalen delas i oren (netto = total x 100 / (100 +
  momssats), halva uppat; momsen ar resten). 1 001 kr med 25 % ger 800,80 +
  200,20. Forut stoppades belopp som inte gick jamnt upp i hela kronor.
- Stripe-utbetalning, agartransaktioner och momsbetalning bokas via oren
  (beloppen ar hela kronor).
- Manuella verifikat, flerradiga verifikat och ingaende balans tar emot belopp
  med hogst tva decimaler (`BigDecimal` i API:t). Fler decimaler ger 400.
  Frontendens falt tar `step="0.01"` och ingaende balans summeras i oren.
  Granskningsloggens beloppskolumn ar hela kronor; vid oren skrivs exakt
  summa i meddelandet.
- Rattelser och makulering av leverantorsfaktura vander debet och kredit
  exakt, oren inklusive. Kravet pa hela kronor ar borttaget.
- Arsbokslutet (`BR`) bokar resultatet exakt, oren inklusive. 422-stoppet ar
  borttaget.

### Momsrapport, momskontroll och momsavrakning

- `VatReport`: varje ruta (forsaljning och utgaende moms per momssats,
  ingaende moms) ar det exakta orebeloppet avrundat en gang till hela kronor
  med `OreMath.DECLARATION_ROUNDING` (`HALF_UP`). Utgaende moms ar summan av
  de tre deklarerade rutorna och moms att betala = utgaende - ingaende.
  Rapporten har ocksa de exakta saldona i oren (`outputVat25Minor`,
  `outputVat12Minor`, `outputVat6Minor`, `inputVatMinor`) och
  `roundingDifferenceMinor` = exakt moms att betala - deklarerad x 100.
- Momsavrakningen (`MOMS`) nollar 2611/2621/2631/2641 med exakta saldon i
  oren, bokar det deklarerade beloppet pa 2650 (eller 1650) och skillnaden pa
  konto 3740 Oresutjamning. Positiv skillnad krediteras 3740, negativ
  debiteras. Verifikatet balanserar alltid i oren (databasens trigger
  kontrollerar det). Konto 3740 laggs till av `AccountSeeder`.
- Momsbetalningen anvander det deklarerade beloppet (hela kronor), sa 2650
  gar jamnt upp.
- Momskontrollen raknar i oren och returnerar belopp med tva decimaler.
  Toleransen ar fortfarande 1 kr per momssats och verifikat; "forsaljning
  utan moms" flaggas nar forvantad moms ar over 1 kr (1 kr forsaljning med
  6 % ger 0,06 kr och flaggas inte).
- Momsbeviset (`/vat-filing-proof`) visar verifikatens exakta summor.
- `/vat-report`, `/vat-control` och `/vat-filing-proof` stoppas inte langre
  av oren. `/vat-report` ger fortfarande 422 om en deklarerad ruta inte ryms i
  heltalsgransen.

### Att bekrafta med redovisningskonsult (oppet)

1. Konto for oresutjamning: 3740 (BAS "Ores- och kronutjamning"). Byts i
   `AccountingService.ORE_ROUNDING_ACCOUNT` och `AccountSeeder`.
2. Avrundning av momsdeklarationens rutor: koden avrundar varje ruta for sig,
   halva uppat (`OreMath.DECLARATION_ROUNDING`). Om konsulten i stallet vill
   att oren stryks (avrundning nedat) ar det en rad att andra. Moms att betala
   raknas fran de avrundade rutorna, sa ruta 49 alltid stammer med rutorna
   10-12 och 48.

### Verifierat 2026-12-05 (lokal testmiljo, syntetiska data)

- 662 enhetstester och 354 databastester (Postgres 16) grona. Nya tester:
  momsavrakning med oresutjamning (enhet och mot databasen, dar
  balanstriggern godkanner verifikatet), manuella verifikat med oren och
  avvisade tre decimaler, flerradiga verifikat som skiljer pa 1 ore avvisas,
  kontantmetodens moms i oren, Stripe-delning i oren, rattelse och
  arsbokslut med oren, `OreMath`.
- Alla frontendkontroller och 91 JS-tester grona.
- End-to-end mot lokal databas: manuellt verifikat pa 12,34 kr bokfort via
  formularet i UI:t; momsrapporten for november (med verifikatet M-5 fran
  steg 2) gav rutorna 500/60/440 kr, exakt utgaende moms 500,10 kr och 0,10 kr
  till oresutjamning (forut 422). Momskontroll och momsbevis svarar 200.

Kvar till steg 4: affarsdokumentens belopp (fakturor, kostnader,
leverantorsfakturor, betalningar, produkter) ar fortfarande hela kronor i API
och databas, och bank- och SIE-importen stoppar fortfarande pa oren.

## Steg 4: vad som andrats (kostnader)

Forsta affarsdokumentet som lagrar oren ar kostnaden (kvittot). Samma monster
som journalen i steg 2:

- `expenses.net_amount`, `vat_amount` och `total_amount` ar `numeric(19,2)`.
  Hela kronor omvandlas utan forlust; ett belopp med fler an tva decimaler
  stoppar migreringen i stallet for att avrundas. Registreras som
  `expense-numeric-v1`.
- Databasvakten for kostnader ar nu `guard_decimal_money_integrity`: den
  tillater tva decimaler men kraver fortfarande att oreskuggan ar exakt
  kronbeloppet * 100. Ovriga affarstabeller har kvar
  `guard_operational_money_integrity` (hela kronor).
- `Expense` har `BigDecimal`-belopp och `Expense.ofMinor(...)`. Totalen ar
  alltid netto + moms i oren. Ett belopp med fler an tva decimaler nekas,
  aldrig avrundas. Konstruktorn med `int` hela kronor finns kvar for kortkop.
- `POST /expenses` tar `netAmount`/`vatAmount` med hogst tva decimaler (400
  annars). Taket ar oforandrat 2 147 483 647 kr, nu raknat i oren.
- Bankimporten har fortfarande hela kronor. En kostnad med oren kan darfor inte
  kopplas till en bankrad; det ger 400 med ett tydligt meddelande i stallet for
  ett missvisande "beloppet matchar inte".
- Revisionsloggens beloppskolumn ar hela kronor. En kostnad med oren loggas
  avrundad dar (samma regel som deklarationen) och det exakta beloppet star i
  meddelandet, t.ex. "(exact total 123.40 SEK)".
- `MoneyMigrationVerifier`: kostnadskolumnerna tillater oren, ny kontroll
  `schema:expenses.numeric`, och bade kontrollpunkten och raknaren for felfria
  dygn raknar bara korningar efter `journal-entry-numeric-v1` och
  `expense-numeric-v1`.
- `scripts/backup-restore-verify.mjs` godkanner kostnader med oren efter
  restore om de ar exakt lika med oreskuggan.
- Frontend: kostnadsformularet tar decimaler (`step="0.01"`, komma eller
  punkt), summor raknas i oren med `addMoney` och belopp visas som
  "123,40 SEK". Kontrollen "netto + moms = total" ar exakt pa oret i stallet
  for med 1 krona tolerans.

Produktion migreras som i steg 2: sakerhetskopia, kor
`db/migrations/001_startup_schema_patch.sql` pa en aterlast kopia, kontrollera
att `net_amount`/`vat_amount`/`total_amount` ar `numeric(19,2)` och att
summorna av `*_minor` ar oforandrade, starta den nya versionen mot kopian och
kor sedan samma fil mot produktion som agare.

### Monster for resterande affarsdokument

Varje dokument ar en egen gren och ett eget verifierat steg, i denna ordning
(minst beroenden forst): leverantorsfakturor och -betalningar, kortkop,
kundfakturor/kredit och kundbetalningar, produkter och tjanster, bank- och
SIE-import. For varje:

1. `DO`-block som byter kolumnerna till `numeric(19,2)` och stoppar vid fler
   an tva decimaler; ny nyckel i `money_migration_ledger`.
2. Vakten byts till `guard_decimal_money_integrity` (eller motsvarande andring
   i den specialvakt tabellen har, t.ex. kundbetalningar).
3. Verifieraren: `oreAllowed` for kolumnerna, `NUMERIC_TABLES`, och
   nyckeln i kontrollpunkt och dygnsraknare.
4. Entitet med `BigDecimal` och `ofMinor`, request med `BigDecimal` och
   `int`-konstruktor kvar, 400 vid fler an tva decimaler.
5. Frontend: inmatning med decimaler, summor med `addMoney`, visning med
   `formatKronor`.
6. Tester: enhet, databas (Postgres) och end-to-end via UI.

Kundfakturor ar storst: fakturaraderna och momsberakningen per rad ska ge
exakt samma totalbelopp som PDF:en och verifikatet, och `InvoicePdfService`
och `InvoiceIssueValidator` ska lasa oren. Bankimporten kommer sist eftersom
den matchar mot alla andra dokument.

### Verifierat 2026-12-05 (lokal testmiljo, syntetiska data)

- 668 enhetstester och 355 databastester (Postgres 16) grona. Nya tester:
  kostnad med oren lagras som `numeric(19,2)` och bokfors exakt
  (5420 98,72 / 2641 24,68 / 1930 123,40), databasvakten nekar en oreskugga
  som inte stammer, tre decimaler nekas, kostnad med oren mot en bankrad
  nekas, verifieraren stoppar om kolumnerna inte ar `numeric(19,2)`.
- Integrationstesterna stadar nu verifikationsregistret efter varje test. En
  verifikation som lamnades kvar av sista testet blev annars "foraldralos" nar
  `create-drop` tog bort journalen, och stoppade nasta korning vid uppstart.
- Alla frontendkontroller och 91 JS-tester grona.
- End-to-end mot lokal databas: migreringen korde vid uppstart
  (`expense-numeric-v1`), kostnaden 98,72 + 24,68 kr med kvitto sparades via
  formularet och visas som 123,40 SEK; verifikatet K-1 har exakta oren.

## Steg 4: leverantorsfakturor och leverantorsbetalningar

Branch `feat/ore-steg4-leverantorer`.

- `supplier_invoices` (total, moms, netto, betalt) och
  `supplier_invoice_payments.amount` blir `numeric(19,2)` (nyckel
  `supplier-numeric-v1`). Samma skydd som for kostnader: migreringen stoppar
  hellre an avrundar, och tabellerna anvander `guard_decimal_money_integrity`.
- Leverantorsfaktura och betalning tar kronor med hogst tva decimaler i API och
  formular (`1250,50`, `100,25`); tre decimaler ger 400, avrundas aldrig.
  Netto ar exakt total minus moms i oren.
- Leverantorsreskontrans aldersanalys, CSV-exporten, periodlasningens och
  bokslutspaketets leverantorsskulder samt reskontrakontrollen 1510/2440
  raknar i oren och visar exakta belopp. De stoppar inte langre pa oren och
  har ingen grans vid 2 147 483 647 kr.
- Om en sparad oreskugga och kronbeloppet pa en leverantorsfaktura inte
  stammer stoppas visning och bokforing med 409 i stallet for att ena vardet
  valjs.
- Betalningshistorikens text: hela kronor skrivs som forut (`100 SEK`), oren
  exakt (`100.25 SEK`), sa aldre kvitton och fingeravtryck stammer.

### Buggar som hittades och rattades pa vagen

- **CORS saknade PATCH.** Alla statusandringar (registrera betalning pa
  leverantorsfaktura m.m.) ar `PATCH`. Nar frontend och API ligger pa olika
  origin blockerade webblasaren anropet, sa betalningen sparades aldrig.
  `PATCH` ar nu tillaten; databastest kontrollerar preflight.
- **Grundboken kunde skickas som trasig JSON.** `GET /journal-entries`
  anvande en "fetch graph", som gor alla lankar utanfor grafen lata. Med en
  bokford kostnad avbrots svaret mitt i JSON (status 200). Nu anvands en "load
  graph"; databastest laser hela listan over HTTP med kostnad och
  leverantorsfaktura.
- **"SEK SEK" i granssnittet.** `formatKronor` lagger sjalv till "SEK";
  dubbla enheter togs bort.

### Kvar som blockerade periodlasning med oren (lost)

Bankavstamningen stoppade med 422 sa fort 1930 hade en rorelse med oren. Det
ar lost i avsnittet "Steg 4: bankrader och bankavstamning" nedan.

### Verifierat 2026-12-05 (lokal testmiljo, syntetiska data)

- 672 enhetstester och 357 databastester (Postgres 16) grona. Nytt:
  leverantorsfaktura 1 250,50 (moms 250,10) betalas med 100,25; databasen har
  `numeric(19,2)`, 2440 krediteras 1 250,50, 1930 100,25; aldersanalysen visar
  1 150,25 kvar och reskontrakontrollen 2440 ar MATCHED; databasvakten nekar
  en oreskugga som inte stammer; tre decimaler nekas.
- Alla frontendkontroller och JS-tester grona (`parseOreInput` testad).
- End-to-end i webblasaren: leverantorsfaktura 1 250,50 skapades via
  formularet, delbetalning 100,25 registrerades, kortet visar 1 150,25 SEK
  kvar och meddelandet "Delbetalning pa 100,25 SEK".

## Steg 4: bankrader och bankavstamning

- `bank_reconciliation_entries.amount` ar `numeric(19,2)` (ledgernyckel
  `bank-numeric-v1`, samma idempotenta DO-block som ovriga dokument: ett
  befintligt belopp med fler an tva decimaler stoppar migreringen i stallet
  for att avrundas). Triggern anvander `guard_decimal_money_integrity`, sa
  databasen nekar en oreskugga som inte ar exakt beloppet * 100.
- `BankReconciliationEntry`, `BankImportRow` och
  `CreateBankReconciliationEntryRequest` tar `BigDecimal` med hogst tva
  decimaler. En rad dar oreskugga och belopp motsager varandra stoppas med 409.
- `BankReconciliationService` och `BankJournalMatchService` raknar i oren
  (`long`) och redovisar exakta kronor. Den gamla grensen pa 2 147 483 647 kr
  for rapportsummor ar borta; en differens redovisas som kritisk punkt i
  stallet for att ge 422.
- Periodlasningens kontroll (`/accounting-period/close-check`) och
  redovisningspaketet visar bankdifferensen exakt (t.ex. "1740.86 SEK").
- Bankimport av kostnader: CSV-filens belopp behaller oren
  (`kronorFromMinor`), kostnaden delas i netto och moms bara nar delningen ar
  exakt pa oret (`exactOreTaxInclusiveSplit`), annars kravs manuell kontroll.
  Ingen moms avrundas i granssnittet.
- Kundbetalningar fran bankraden tas sedan steget kundfakturor i oren och
  jamfors mot kvar att betala i oren; beloppet avrundas aldrig.
- SIE-import (2026-12-05): ett tvaradigt SIE-verifikat med oren bokfors med
  exakt belopp. Balansen kontrolleras i oren och beloppet skickas som kronor
  med hogst tva decimaler fran samma oren (`kronorFromMinor`); backend nekar
  fler an tva decimaler. Databastest: 100,01 med underlag ger 10001 oren i
  debet och kredit, 100,001 nekas med 400. Flerradiga SIE-verifikat kraver
  fortfarande manuell hantering (oforandrat).

### Verifierat 2026-12-05 (lokal testmiljo, syntetiska data)

- Alla enhetstester och 358 databastester (Postgres 16) grona. Nytt
  databastest: kostnad 98,72 + 24,68 kopplad till bankrad -123,40; databasen
  har `numeric(19,2)` och -12340 i oreskuggan, bankavstamningen visar
  differens 0 och inga kritiska punkter, periodkontrollen svarar 200 utan
  orestopp, tre decimaler nekas och databasvakten nekar en felaktig skugga.
- Alla frontendkontroller och 218 JS-tester grona (bankrad med oren skickas
  exakt, 1.005 och 0.1+0.2 nekas, kundbetalning med oren nekas).
- Mot utvecklingsdatabasen: `close-check` som tidigare gav 422 "innehaller
  oren" svarar nu 200 med de verkliga blockerarna. I webblasaren lastes en
  bank-CSV med -61,60 in; kostnaden bokfordes som 49,28 + 12,32 och bankraden
  lankades.

## Steg 4: kortkop

- `card_purchases` (netto, moms, total) ar `numeric(19,2)` med exakta
  oreskuggor (ledgernyckel `card-numeric-v1`, decimalvakt i databasen).
- `POST /card-purchases` tar `totalAmount`/`vatAmount` med hogst tva
  decimaler (400 annars). Netto ar total minus moms i oren.
- Bokforing av kortkop som kostnad gar via `Expense.ofMinor` utan
  avrundning; det tidigare stoppet "innehaller oren" ar borta. Ett kortkop dar
  skugga och belopp motsager varandra stoppas med 409.
- Formularet tar decimaler (`parseOreInput`), summor och belopp visas med
  `formatKronor`.

Verifierat 2026-12-05: alla enhetstester, 359 databastester och alla
frontendkontroller grona. Databastest: kortkop 61,60 (moms 12,32) lagras
exakt, bokfors med 2890 kredit 61,60 och 2641 debet 12,32, databasvakten
nekar en felaktig skugga. Mot utvecklingsdatabasen skapades och bokfordes
samma kortkop via API:t och periodkontrollen svarar 200.

## Steg 4: kundfakturor, kundbetalningar, kredit och produkter

- `products` (pris, rabattpris), `customer_orders` (sju beloppskolumner) och
  `invoice_payments` (belopp) ar `numeric(19,2)` med exakta oreskuggor
  (ledgernyckel `invoice-numeric-v1`, decimalvakt i databasen). Schemapatchen
  avrundar aldrig: en rad med fler an tva decimaler stoppar uppstarten.
- Produktpris och rabatt tas med hogst tva decimaler (400 annars).
- Fakturans moms raknas i oren och avrundas en gang per faktura, halva uppat
  (half away from zero), fran nettot i oren. Exempel: 3 x 49,30 = 147,90,
  moms 25 % = 36,975 -> 36,98, total 184,88. Redovisningskonsult ska bekrafta
  regeln (se nedan).
- Inbetalning, aterbetalning, kreditfaktura, pamminnelse, export (CSV med
  kronor och oren samt orekolumner), PDF, e-post (`{belopp}` med decimalkomma),
  kundreskontra och Stripe (webhookens `amount_total` ar redan i oren) gar
  exakt i oren. Alla tidigare stopp "innehaller oren" for kundfakturor ar borta.
- Metoder som tidigare tog hela kronor och nu tar oren har bytt namn till
  `*Minor`, sa att gamla anrop inte kan kompilera och tyst skicka kronor.
- Belopp over det gamla intervallet (Integer.MAX_VALUE kronor) stoppas med ett
  tydligt fel; rapportsummor over gransen ger 422 `REPORT_AMOUNT_LIMIT`.
- Gransnittet tar decimaler i pris-, rabatt-, betalnings- och
  aterbetalningsfalten och jamfor belopp i oren.

### Att bekrafta med redovisningskonsult (oppet)

- Fakturamoms avrundas till hela oren, halva uppat, en gang per faktura (inte
  per rad).

### Verifierat 2026-12-05 (lokal testmiljo, syntetiska data)

674 enhetstester, 359 databastester, 218 JS-tester och alla frontendkontroller
grona. Databastest: produkt 49,30 x 3 ger 147,90 / 36,98 / 184,88; delbetalning
84,87 och restbetalning 100,01 bokfors exakt; betalning 0,001 nekas med 400;
kreditfaktura -184,88 och aterbetalning 0,88 bokfors exakt; Stripe-betalning
50,01 (5001 oren) bokfors exakt. Mot utvecklingsdatabasen skapades produkten
och fakturan via API:t med samma belopp (testdata togs bort efterat).

## Steg 4: sista flodena och sista stoppen (2026-12-05)

- Agartransaktioner (`owner_transactions.amount`, nyckel `owner-numeric-v1`) och
  Stripe-utbetalningar (`stripe_payouts` brutto, avgift, netto, nyckel
  `stripe-numeric-v1`) ar `numeric(19,2)` med exakta oreskuggor och
  decimalvakt. API:erna tar kronor med hogst tva decimaler (400 annars) och
  bokfor exakt i oren. Det finns ingen helkronekonstruktor kvar (`ofMinor`).
- Manuell Stripe-webbforsaljning tar totalbelopp med oren; netto och moms delas
  en gang i oren i backend (`createStripeExternalSaleEntriesMinor`).
- Anlaggningstillgangar och periodiseringar (lokala underlag som leder till ett
  manuellt verifikat) tar oren.
- Journalexporten, momsdeklarationsarkivet och periodstangningens lista over
  senbokforda verifikat stoppar inte langre pa oren; de visar exakta belopp.
  Revisionsloggens beloppskolumn (hela kronor) avrundas med deklarationsregeln
  och verifikaten behaller exakta oren.
- Kvar i hela kronor, med avsikt: revisionsloggens beloppskolumn och
  momsdeklarationens rutor. Decimaler dar stoppas fortfarande av
  `MoneyMigrationVerifier`.
- `API_MINOR_UNIT_AUTHORITATIVE` ar `true` (egen commit). Systemstatus visar
  `unit=ore` och `supportsMinorUnits=true`; `productionBookkeepingReady` blir
  sant forst nar `readyForAuthoritativeCutover` ar sant, dvs. efter villkor 2
  och 3 i produktion. Granssnittets sparr for riktig data kraver bada.

Verifierat 2026-12-05: 675 enhetstester, 363 databastester, 217 JS-tester och
alla frontend- och skriptkontroller grona. Databastester: agaruttag 1234,56 och
Stripe-utbetalning 1000,50 / avgift 29,37 / netto 971,13 lagras och bokfors
exakt; tre decimaler nekas; databasvakten nekar felaktiga skuggor.

## Steg 5: overgang (checklista)

`MoneyMigrationVerifier` satter `readyForAuthoritativeCutover=true` forst nar
alla tre villkoren nedan ar uppfyllda. Status syns i penningkontrollens
`cutoverBlockers`.

1. **API och bokforingsfloden ar orebaserade.** `API_MINOR_UNIT_AUTHORITATIVE`
   ar en konstant i `MoneyMigrationVerifier` och ar `false`. Den far andras
   till `true` (i en egen, granskad andring) forst nar steg 4 ar klart for
   alla dokument ovan, dvs. nar inget skrivflode langre tar eller lagrar hela
   kronor och ingen `wholeKrona`-omvandling finns kvar utom i
   revisionsloggen och deklarationens rutor.
2. **Sju dygn i foljd med felfria fullkontroller** (UTC-dygn, `issue_count=0`)
   i produktion, alla efter den senaste schemaandringen
   (`expense-numeric-v1`, `supplier-numeric-v1`, `card-numeric-v1`,
   `invoice-numeric-v1`, `owner-numeric-v1`, `stripe-numeric-v1`). Kontrollen kors vid uppstart
   och nattligen; ett enda blockerat korning nollstaller raknaren.
3. **Restore-repetition.** Kor `scripts/backup-restore-verify.mjs` mot en
   farsk produktionskopia enligt [backup och restore](backup-restore-runbook.md).
   Resultatet registreras i `money_migration_ledger` och krav ar att alla
   oreskuggor stammer och att verifikaten balanserar i oren.

Utover de automatiska villkoren:

4. **Redovisningskonsult granskar** och bekraftar skriftligt:
   - konto 3740 for oresutjamning,
   - avrundning av momsdeklarationens rutor (halva uppat per ruta, moms att
     betala fran de avrundade rutorna),
   - ett exempel pa momsavrakning med oresutjamning och en kostnad med oren
     (verifikat och momsrapport).
5. **Dokumentation**: denna plan, [money-safety](money-safety.md) och
   go-live-beslutet uppdateras med datum, versionsnummer och vem som beslutat.

Status 2026-12-05: villkor 1 ar uppfyllt i koden (`API_MINOR_UNIT_AUTHORITATIVE=true`,
se avsnittet ovan). Villkor 2-5 ar inte uppfyllda. Punkt 2 och 3 kan bara goras
i produktion och kan inte klarmarkeras fran en utvecklingsmiljo; punkt 4 kraver
redovisningskonsultens skriftliga besked.

