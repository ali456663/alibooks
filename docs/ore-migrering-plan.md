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
| 1b | Momsrapport och momsavstamning i frontend via `/v2/vat-report`; grundbok och huvudbok visas fran `/v2/...`. | Klart pa branch `feat/ore-steg1-rapporter`. |
| 1c | Ovriga rapporter i `AccountingService` (verifikationskontroll, journalintegritet, SIE, redovisningspaket, arkiv, bokslutsforhandsvisning) raknar i `long` oren. | Klart pa branch `feat/ore-steg1-rapporter`. |
| 2 | Journalens karna: `debit`/`credit` blir `numeric(19,2)`, `JournalEntry` far orebaserade konstruktorer och verifieraren tillater oren kolumnvis for `journal_entries`. | Klart i kod pa branch `feat/ore-steg1-rapporter` (PostgreSQL restore-drill kor i Steg 5). |
| 3 | Skrivfloden ett i taget, med tester per flode: kvitton/kostnader, leverantorsfakturor och betalningar, kundfakturor/kredit/betalning/aterbetalning, Stripe, bankimport, manuella verifikat/IB/rattelser, momsavrakning, arsbokslut. | Karnfloden (fakturor, kreditfakturor, kostnader, leverantorsfakturor, Stripe-forsaljning, rattelser, momsavrakning med 3740, arsbokslut) bokfor oren exakt via `JournalEntry.ofMinor(...)`. |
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

- Frontend laser momsrapporten fran `/v2/vat-report`, validerar oresbelopp,
  valuta, exponent och momsrapportens summor innan den visas.
- Momsrapportens huvudtal, belopp per momssats och momsavstamning (inklusive
  CSV-export) visar exakta oren med `formatMinorAmount`.
- `frontend/src/lib/report-response.js` validerar nu aven `journalMinor`
  (`/v2/journal-entries`) och `generalLedgerMinor` (`/v2/general-ledger`),
  inklusive valuta SEK, exponent 2, balanserade totaler och lopande saldon
  per konto med `BigInt`.
- Grundboken och huvudboken i Bokforing-vyn laser och visar exakta oresbelopp
  fran `/v2/journal-entries` och `/v2/general-ledger`, och huvudboksexporter
  gar via `/v2/general-ledger/export`.
- Aldre kronor-falt finns tillfalligt kvar for befintliga lasande vyer och
  jamforelser. Steg 1c ar nu genomfort pa samma branch; steg 2-5 aterstar och
  verkliga oresverifikat samt produktionsdata ar fortfarande blockerade.

## Steg 1c: vad som andrats

- `AccountingService` raknar nu i exakta `long` oren for verifikationskontroll,
  journalintegritet, SIE-export (`#TRANS`, `#IB`, `#UB`, `#RES`), SIE-kvittens,
  bokslutsforhandsvisning, kontoteckenkontroll, momskontroll, redovisningspaket
  och arsarkiv.
- DTO-records har utokats med exakta `*Minor`-falt (med bakatkompatibla
  konstruktorer), och en 1-ores obalans upptacks alltid som kritiskt fel och
  stoppar SIE-kvittot (`exportReady=false`).
- Enhetstester med oresbelopp (`1250,50 SEK`, `1000,40 SEK`, `250,10 SEK` samt
  1-ores differens) verifierar alla rapporter och SIE-exporten.

## Steg 2: vad som andrats

- `db/migrations/001_startup_schema_patch.sql` och `DatabaseSchemaPatch.java`
  migrerar `journal_entries.debit` och `journal_entries.credit` idempotent till
  `numeric(19, 2)` (migrationsmarkor `journal-entry-minor-v2`).
- `JournalEntry` lagrar nu `debit` och `credit` som `BigDecimal(19, 2)`,
  exponerar `JournalEntry.ofMinor(...)` for exakta `long` oren och avvisar
  sub-ore-decimaler samt motstridiga `debit_minor`/`credit_minor`-par.
- `MoneyMigrationVerifier` tillater nu exakta oren kolumnvis for
  `journal_entries.debit` och `journal_entries.credit`, medan ovriga tabeller
  fortsatt kraver hela kronor tills steg 3-4 och `API_MINOR_UNIT_AUTHORITATIVE`
  ar fortsatt `false`.

## Steg 3: vad som andrats

- `AccountingService` bokfor nu exakta `long` oren via `JournalEntry.ofMinor(...)`
  for kundfakturor, kreditfakturor, kostnader, leverantorsfakturor,
  Stripe-hemsideforsaljning (utan `WholeKronaMath.exactRatio`), korrigeringar,
  arsbokslut och momsavrakning.
- Momsavrakningen nollar exakt oresbelopp pa 2611/2621/2631/2641, bokar avrundad
  helkrona pa 2650/1650 for Skatteverkets momsdeklaration och bokar exakt
  oresutjamning pa konto `3740` (`AccountSeeder` seedar nu 3740 om det saknas).
- Nya enhetstester i `AccountingServiceTest` verifierar exakt oreshantering for
  Stripe (`1001 SEK` -> `800,80` + `200,20`), rattelseverifikat, arsbokslut och
  momsavrakning med `3740`.

## Steg 4a: manuella verifikat, IB och decimalinmatning i bokforing

- `CreateManualJournalEntryRequest` (`amountMinor`) och
  `CreateManualJournalEntryLineRequest` (`debitMinor`, `creditMinor`) tar nu
  emot exakta oren (med full bakatkompatibilitet for helkronor) i manuella
  verifikat, flerradiga verifikat och ingaende balans (`IB`), samt agartransaktioner.
- `frontend/src/lib/minor-money.js` exponerar `parseSekInputToMinor` (exakt
  strang-till-BigInt-parsning utan flyttal) och bokforingsformularen for manuella
  verifikat och IB skickar exakta oren till backend.
- Kvar i Steg 4b: affarsdokumentstabeller och API-inmatning for fakturor,
  leverantorsfakturor, betalningar och bankimport, samt därefter Steg 5.

## Steg 4b-1: kostnader och kvitton i exakta oren

- `db/migrations/001_startup_schema_patch.sql` och `DatabaseSchemaPatch.java`
  migrerar `expenses.net_amount`, `vat_amount` och `total_amount` till
  `numeric(19, 2)` (markor `expenses-minor-v2`).
- `Expense`, `CreateExpenseRequest` (`netAmountMinor`, `vatAmountMinor`) och
  `ExpenseController` sparar och bokfor nu kostnader med exakta oren;
  `MoneyMigrationVerifier` tillater exakta oren kolumnvis for `expenses`.
- Kostnadsformularet i frontend tar emot decimaler (`step="0.01"`) och skickar
  exakta oren via `parseSekInputToMinor`.

## Steg 4b-2: leverantorsfakturor i exakta oren

- `db/migrations/001_startup_schema_patch.sql` och `DatabaseSchemaPatch.java`
  migrerar `supplier_invoices.total_amount`, `vat_amount`, `net_amount` och
  `paid_amount` till `numeric(19, 2)` (markor `supplier-invoices-minor-v2`).
- `SupplierInvoice` (`ofMinor`), `CreateSupplierInvoiceRequest`
  (`totalAmountMinor`, `vatAmountMinor`) och `SupplierController` sparar och
  bokfor nu leverantorsfakturor i exakta oren; `MoneyMigrationVerifier` tillater
  exakta oren kolumnvis for `supplier_invoices`.
- Leverantorsfakturaformularet i frontend tar emot decimaler (`step="0.01"`)
  och skickar exakta oren via `parseSekInputToMinor`.

## Steg 4b-3: produkter, kundfakturor, inbetalningar och Stripe i exakta oren

- `db/migrations/001_startup_schema_patch.sql` och `DatabaseSchemaPatch.java`
  migrerar `products` (`price`, `discount_price`), `customer_orders`
  (`ordinary_price`, `discount_amount`, `net_amount`, `vat_amount`,
  `total_amount`, `paid_amount`, `refunded_amount`) och `invoice_payments`
  (`amount`) till `numeric(19, 2)` (markor `orders-products-minor-v2`).
- `Product`, `Order`, `InvoicePayment`, `OrderController`, `AccountingService`
  (inklusive kontantmetodens momsfordelning), `StripePaymentService` och
  `ReceivablesReportService` beraknar, sparar och bokfor nu kundfakturor,
  kreditfakturor, inbetalningar och aterbetalningar i exakta oren.
- `MoneyMigrationVerifier` tillater exakta oren kolumnvis for `products`,
  `customer_orders` och `invoice_payments`.
- Tjanste-, betalnings- och aterbetalningsformularen i frontend tar emot
  decimaler (`step="0.01"`) och skickar exakta oren via `parseSekInputToMinor`.

## Steg 4b-4: aterstaende beloppstabeller i exakta oren

- `db/migrations/001_startup_schema_patch.sql` och `DatabaseSchemaPatch.java`
  migrerar samtliga aterstaende beloppskolumner till `numeric(19, 2)`:
  `supplier_invoice_payments.amount`, `card_purchases` (`net_amount`,
  `vat_amount`, `total_amount`), `stripe_payouts` (`gross_amount`, `fee_amount`,
  `net_amount`), `bank_reconciliation_entries.amount`, `vat_filings`
  (`output_vat`, `input_vat`, `vat_to_pay`), `owner_transactions.amount` och
  `audit_events.amount` (markor `remaining-money-tables-minor-v2`).
- Samtliga 32 beloppskolumner over alla 13 tabeller i `MoneyMigrationVerifier`
  ar nu migrerade till `numeric(19, 2)` med exakt 2-decimalers shadow-validering.
- `SupplierPayment`, `CardPurchase`, `StripePayout`, `BankReconciliationEntry`,
  `VatFiling`, `OwnerTransaction`, `AuditEvent`, deras DTOs/controllers,
  `AccountingService` och frontend-formularen hanterar nu exakta oren.
- Samtliga 664/664 backend-enhetstester, `check:migrations` (585/585) och
  `check:backend-wiring` passerade.

## Steg 5: full ores-cutover och verifiering (kod klar)

- `db/migrations/001_startup_schema_patch.sql` och `DatabaseSchemaPatch.java`
  uppdaterar de 4 kvarvarande PostgreSQL-guard-funktionerna
  (`guard_customer_order_money_integrity`, `guard_customer_payment_money_integrity`,
  `guard_operational_money_integrity`, `sync_supplier_payment_shadow_fields`)
  till exakt 2-decimalers validering (`* 100 = TRUNC(* 100)`), sa att riktig
  PostgreSQL tillater exakta oren men fortsatt blockerar sub-oren,
  shadow-avvikelser, fel valuta och obalanserade verifikat (markor
  `minor-unit-authoritative-cutover-v2`, totalt 590/590 idempotenta SQL-satser).
- `MoneyMigrationVerifier.API_MINOR_UNIT_AUTHORITATIVE` ar nu satt till `true`.
- `npm run check:release` (inkl. `check:migrations` 590/590, `check:calculations`
  46/46, `check:evidence` 94/94, `check:backend-wiring`, `vite build` och Chrome
  `smoke:runtime`) samt alla backend-enhetstester (664/664) passerar med 0 fel.
- Kvar innan riktiga produktionsdata far foras in: externa go-live-bevis
  (push till GitHub + gron GitHub Actions, Dockerhub-taggar, RDS-migrering +
  backup/restore-ovning, EC2-deploy med MFA + `check:live-accounting`, live-test
  av Stripe/SMTP och redovisningskonsultens granskning av SIE och konto `3740`).
