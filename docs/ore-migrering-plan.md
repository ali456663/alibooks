# Plan: fullt orestod i bokforingen

Status 2026-12-04. Mal: alla belopp ska kunna bokforas, rapporteras och
exporteras exakt pa oren. Planen ar uppdelad i steg som var for sig kan
testas och slappas. Inget steg andrar historiska verifikat.

Bakgrund: journalens auktoritativa kolumner `debit` och `credit` ar heltal i
SEK. Kolumnerna `debit_minor` och `credit_minor` ar oreskuggor som triggers
haller lika med legacy * 100. Databasens balansspar raknar redan i oren.
`MoneyMigrationVerifier` stoppar uppstart om ett legacybelopp har oren innan
`API_MINOR_UNIT_AUTHORITATIVE` ar sant. Se [beloppssakerhet](money-safety.md).

## Ordning och skal

Lasvagar migreras fore skrivvagar. Annars skulle en enda verifikation med oren
stoppa de rapporter som annu raknar i hela kronor.

| Steg | Innehall | Klart nar |
| --- | --- | --- |
| 1a | Frontend laser resultat- och balansrapport fran `/v2/...` och visar oren. | Klart pa branch `feat/ore-steg1-rapporter`. |
| 1b | Momsrapport och momsavstamning i frontend via `/v2/vat-report`; grundbok och huvudbok raknar och visar exakta oren. | Klart pa branch `feat/ore-steg1b-moms-grundbok`. |
| 1c | Ovriga rapporter i `AccountingService` (verifikationskontroll, journalintegritet, SIE, redovisningspaket, arkiv, bokslutsforhandsvisning) raknar i `long` oren. | Klart pa branch `feat/ore-steg1c-rapporter` for alla journalbaserade rapporter. Momsrapporten (gammal) och reskontra/bank foljer med steg 3 och 4. |
| 2 | Journalens karna: `debit`/`credit` blir `numeric(19,2)`, `JournalEntry` far orebaserade konstruktorer och verifieraren tillater oren kolumnvis for `journal_entries`. | En verifikation med oren kan sparas, balanseras och lasas efter restore. |
| 3 | Skrivfloden ett i taget, med tester per flode: kvitton/kostnader, leverantorsfakturor och betalningar, kundfakturor/kredit/betalning/aterbetalning, Stripe, bankimport, manuella verifikat/IB/rattelser, momsavrakning, arsbokslut. | Varje flode bokfor oren exakt; `WholeKronaMath.exactRatio` behovs inte langre. |
| 4 | Affarsdokument och API: belopp i fakturor, kostnader, leverantorsfakturor och betalningar lagras och tas emot i oren; frontendens inmatning tar decimaler. | API-kontrakt i oren for alla skrivvagar. |
| 5 | Overgang: `API_MINOR_UNIT_AUTHORITATIVE`, sju dygns felfria nattkontroller, restore-repetition, uppdaterad dokumentation och granskning av redovisningskonsult. | `readyForAuthoritativeCutover=true` och go-live-beslutet uppdaterat. |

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
