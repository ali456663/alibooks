import assert from "node:assert/strict";
import test from "node:test";
import { readReportResponse } from "../frontend/src/lib/report-response.js";
import { readSubledgerResponse } from "../frontend/src/lib/subledger-response.js";
import { formatMinorAmount, parseSekInputToMinor } from "../frontend/src/lib/minor-money.js";

const row = { accountNumber: "5420", accountName: "Cost", amount: 300 };
const profit = { totalRevenue: 0, totalExpenses: 300, result: -300, revenue: [], expenses: [row] };
const reply = (data, ok = true) => ({ ok, json: async () => data });
const fallback = "Report unavailable";

function minorTrial(amount = 125050) {
  return {
    currencyCode: "SEK", minorUnitExponent: 2,
    openingDebitTotalMinor: 0, openingCreditTotalMinor: 0,
    periodDebitTotalMinor: amount, periodCreditTotalMinor: 0,
    closingDebitTotalMinor: amount, closingCreditTotalMinor: 0, differenceMinor: amount,
    lines: [{ accountNumber: "1930", accountName: "Bank", openingDebitMinor: 0,
      openingCreditMinor: 0, periodDebitMinor: amount, periodCreditMinor: 0,
      closingDebitMinor: amount, closingCreditMinor: 0 }]
  };
}

for (const amount of [0, 1, 125050, 2147483648, Number.MAX_SAFE_INTEGER]) {
  test(`minor trial preserves exact amounts and differences: ${amount}`, async () => {
    const report = minorTrial(amount);
    assert.deepEqual(await readReportResponse(reply(report), "trialMinor", fallback), report);
  });
}

test("minor trial accepts a credit balance and a signed one-cent difference", async () => {
  const report = minorTrial(0);
  Object.assign(report.lines[0], { periodCreditMinor: 1, closingCreditMinor: 1 });
  Object.assign(report, { periodCreditTotalMinor: 1, closingCreditTotalMinor: 1, differenceMinor: -1 });
  assert.equal((await readReportResponse(reply(report), "trialMinor", fallback)).differenceMinor, -1);
});

const minorCorruptions = [
  report => { report.currencyCode = "EUR"; },
  report => { report.minorUnitExponent = 0; },
  report => { delete report.periodDebitTotalMinor; },
  report => { report.lines[0].periodDebitMinor = "125050"; },
  report => { report.lines[0].periodDebitMinor = 0.01; },
  report => { report.lines[0].periodDebitMinor = Number.MAX_SAFE_INTEGER + 1; },
  report => { report.lines[0].periodDebitMinor = -1; },
  report => { report.lines[0].accountNumber = " "; },
  report => { report.lines.push({ ...report.lines[0] }); },
  report => { report.lines[0].closingDebitMinor++; },
  report => { report.periodDebitTotalMinor++; },
  report => { report.differenceMinor++; },
  report => { report.lines[0].openingDebitMinor = report.lines[0].openingCreditMinor = 1; },
  report => { report.lines[0].closingDebitMinor++; report.lines[0].closingCreditMinor = 1; }
];
minorCorruptions.forEach((corrupt, index) => test(`minor trial rejects contradictory payload ${index}`, async () => {
  const report = minorTrial();
  corrupt(report);
  await assert.rejects(readReportResponse(reply(report), "trialMinor", fallback), { message: fallback });
}));

test("minor trial rejects totals outside the safe JSON range even when each line is safe", async () => {
  const report = minorTrial(Number.MAX_SAFE_INTEGER);
  report.lines.push({ ...minorTrial(1).lines[0], accountNumber: "1910" });
  await assert.rejects(readReportResponse(reply(report), "trialMinor", fallback), { message: fallback });
});

test("minor currency formatting never rounds through decimal floating-point division", () => {
  assert.equal(formatMinorAmount(1, "en"), "0.01 SEK");
  assert.equal(formatMinorAmount(-1, "en"), "-0.01 SEK");
  assert.equal(formatMinorAmount(125050, "en"), "1,250.50 SEK");
  assert.equal(formatMinorAmount(Number.MAX_SAFE_INTEGER, "en"), "90,071,992,547,409.91 SEK");
  assert.equal(formatMinorAmount(1, "sv"), "0,01 SEK");
  for (const invalid of [NaN, Infinity, 1.5, "100", null, Number.MAX_SAFE_INTEGER + 1]) {
    assert.throws(() => formatMinorAmount(invalid));
  }
});

const reconciliation = {
  asOf: "2026-07-31", accountingMethod: "INVOICE_METHOD", status: "MATCHED",
  accounts: ["1510", "2440"].map(accountNumber => ({ accountNumber, subledgerBalance: 75, ledgerBalance: 75,
    difference: 0, status: "MATCHED", unlinkedEntryCount: 0, undatedEntryCount: 0, differences: [] }))
};

test("subledger response accepts exact account matches and explicit unsupported method", async () => {
  await readSubledgerResponse(reply(reconciliation), reconciliation.asOf, fallback);
  const unsupported = structuredClone(reconciliation);
  unsupported.accountingMethod = "CASH_METHOD";
  unsupported.status = "UNSUPPORTED_METHOD";
  unsupported.accounts.forEach(row => { row.status = "UNSUPPORTED_METHOD"; row.difference = null; });
  await readSubledgerResponse(reply(unsupported), reconciliation.asOf, fallback);
});

test("subledger response preserves opposite invoice differences with a matching total", async () => {
  const report = structuredClone(reconciliation);
  report.status = report.accounts[0].status = "REVIEW_REQUIRED";
  report.accounts[0].differences = [
    { invoiceId: 1, subledgerBalance: 50, ledgerBalance: 25, difference: -25 },
    { invoiceId: 2, subledgerBalance: 25, ledgerBalance: 50, difference: 25 }
  ];
  const parsed = await readSubledgerResponse(reply(report), reconciliation.asOf, fallback);
  assert.equal(parsed.accounts[0].difference, 0);
  assert.equal(parsed.status, "REVIEW_REQUIRED");
});

const corruptions = [
  report => { report.asOf = "2026-07-30"; },
  report => { report.accounts = []; },
  report => { report.accounts[1].accountNumber = "1510"; },
  report => { report.accounts[0].ledgerBalance = "75"; },
  report => { report.accounts[0].ledgerBalance = 75.5; },
  report => { report.accounts[0].ledgerBalance = 2147483648; },
  report => { report.accounts[0].difference = 20; },
  report => { report.accounts[0].difference = null; },
  report => { report.accounts[0].unlinkedEntryCount = -1; },
  report => { report.accounts[0].unlinkedEntryCount = 1; },
  report => { report.accounts[0].undatedEntryCount = 1; },
  report => { report.status = "REVIEW_REQUIRED"; },
  report => { report.accounts[0].differences = [{}]; },
  report => { report.accounts[0].status = "NO_DATA"; },
  report => { report.accountingMethod = "CASH_METHOD"; },
  report => { report.status = "all_good"; }
];
corruptions.forEach((corrupt, index) => test(`subledger response rejects contradictory successful payload ${index}`, async () => {
  const report = structuredClone(reconciliation);
  corrupt(report);
  await assert.rejects(readSubledgerResponse(reply(report), reconciliation.asOf, fallback), { message: fallback });
}));

test("subledger response rejects failed requests and unreadable JSON", async () => {
  await assert.rejects(readSubledgerResponse(reply({ message: "History incomplete" }, false), reconciliation.asOf, fallback), { message: "History incomplete" });
  await assert.rejects(readSubledgerResponse({ ok: true, json: async () => { throw new Error("bad JSON"); } }, reconciliation.asOf, fallback), { message: fallback });
});

test("preserves a real loss and valid empty reports", async () => {
  assert.equal((await readReportResponse(reply(profit), "profit", fallback)).result, -300);
  assert.equal((await readReportResponse(reply({ totalRevenue: 0, totalExpenses: 0, result: 0, revenue: [], expenses: [] }), "profit", fallback)).result, 0);
});

test("accepts valid balance, VAT and trial balance", async () => {
  await readReportResponse(reply({ totalAssets: 0, totalLiabilitiesAndEquity: 0, difference: 0, assets: [], liabilitiesAndEquity: [] }), "balance", fallback);
  await readReportResponse(reply({ outputVat: 0, inputVat: 300, vatToPay: -300 }), "vat", fallback);
  await readReportResponse(reply({ openingDebitTotal: 0, openingCreditTotal: 0, periodDebitTotal: 0, periodCreditTotal: 0, closingDebitTotal: 0, closingCreditTotal: 0, difference: 0, lines: [] }), "trial", fallback);
});

for (const data of [null, [], {}, { message: "Error payload with status 200" },
  { ...profit, revenue: null }, { ...profit, expenses: [{}] },
  { ...profit, result: "-300" }, { ...profit, result: 0.5 },
  { ...profit, result: Number.MAX_SAFE_INTEGER + 1 }, { ...profit, result: NaN },
  { ...profit, expenses: [{ ...row, accountName: {} }] }]) {
  test(`rejects malformed successful response ${JSON.stringify(data)}`, async () => {
    await assert.rejects(readReportResponse(reply(data), "profit", fallback), { message: fallback });
  });
}

for (const kind of ["profit", "balance", "vat", "trial"]) {
  test(`${kind} propagates explicit report limit without treating it as data`, async () => {
    await assert.rejects(readReportResponse(reply({ code: "REPORT_AMOUNT_LIMIT", message: "Rapporten har stoppats" }, false), kind, fallback), { message: "Rapporten har stoppats" });
  });
}

test("uses safe fallback when server error has no usable text", async () => {
  await assert.rejects(readReportResponse(reply({ message: {} }, false), "profit", fallback), { message: fallback });
});

for (const kind of ["profit", "balance", "vat", "trial", "trialMinor"]) {
  test(`${kind} stops on stored ledger corruption instead of returning report data`, async () => {
    const error = { code: "LEDGER_MONEY_INTEGRITY", message: "Bokforingsraden har oforenliga belopp eller valuta." };
    await assert.rejects(readReportResponse(reply(error, false), kind, fallback), { message: error.message });
  });
}

test("rejects unreadable JSON", async () => {
  await assert.rejects(readReportResponse({ ok: false, json: async () => { throw new SyntaxError("Invalid JSON"); } }, "profit", fallback));
});

function minorProfit() {
  return {
    periodFrom: "2026-01-01", periodTo: "2026-12-31", currencyCode: "SEK", minorUnitExponent: 2,
    revenue: [{ accountNumber: "3041", accountName: "Sales", amountMinor: 125050 }],
    expenses: [{ accountNumber: "5420", accountName: "Cost", amountMinor: 30001 }],
    totalRevenueMinor: 125050, totalExpensesMinor: 30001, resultMinor: 95049
  };
}

function minorBalance() {
  return {
    asOfDate: "2026-12-31", currencyCode: "SEK", minorUnitExponent: 2,
    assets: [{ accountNumber: "1930", accountName: "Bank", amountMinor: 95049 }],
    liabilitiesAndEquity: [
      { accountNumber: "2010", accountName: "Prior years", amountMinor: 50 },
      { accountNumber: "2019", accountName: "Year result", amountMinor: 94999 }
    ],
    totalAssetsMinor: 95049, totalLiabilitiesAndEquityMinor: 95049, differenceMinor: 0
  };
}

function minorVat() {
  return {
    periodFrom: "2026-01-01", periodTo: "2026-03-31", currencyCode: "SEK", minorUnitExponent: 2,
    salesBase25Minor: 125050, outputVat25Minor: 31263,
    salesBase12Minor: 0, outputVat12Minor: 0,
    salesBase6Minor: 0, outputVat6Minor: 0,
    outputVatMinor: 31263, inputVatMinor: 1234, vatToPayMinor: 30029, settled: false
  };
}

test("minor VAT retains exact ore and supports older read-only comparisons", async () => {
  const report = await readReportResponse(reply(minorVat()), "vatMinor", fallback);
  assert.equal(report.vatToPayMinor, 30029);
  assert.equal(report.vatToPay, 300.29);
  assert.equal(report.salesBase25Minor, 125050);
  assert.equal(formatMinorAmount(report.outputVatMinor, "sv"), "312,63 SEK");
});

const vatCorruptions = [
  r => { r.currencyCode = "EUR"; },
  r => { r.minorUnitExponent = 0; },
  r => { r.settled = "false"; },
  r => { r.outputVat25Minor = "31263"; },
  r => { r.outputVat25Minor = 312.63; },
  r => { r.outputVat25Minor = Number.MAX_SAFE_INTEGER + 1; },
  r => { r.outputVatMinor++; },
  r => { r.vatToPayMinor++; },
  r => { delete r.inputVatMinor; }
];
vatCorruptions.forEach((corrupt, index) => test(`minor VAT rejects contradictory payload ${index}`, async () => {
  const report = minorVat();
  corrupt(report);
  await assert.rejects(readReportResponse(reply(report), "vatMinor", fallback), { message: fallback });
}));

test("minor VAT propagates a ledger integrity failure", async () => {
  await assert.rejects(readReportResponse(reply({ message: "Ledger integrity failed" }, false), "vatMinor", fallback),
    { message: "Ledger integrity failed" });
});

test("minor profit keeps exact ore and adds kronor fields for older views", async () => {
  const report = await readReportResponse(reply(minorProfit()), "profitMinor", fallback);
  assert.equal(report.resultMinor, 95049);
  assert.equal(report.result, 950.49);
  assert.equal(report.totalExpenses, 300.01);
  assert.equal(report.revenue[0].amountMinor, 125050);
  assert.equal(report.revenue[0].amount, 1250.5);
  assert.equal(formatMinorAmount(report.resultMinor, "sv").replace(/\s/g, " "), "950,49 SEK");
});

test("minor balance keeps exact ore and adds kronor fields for older views", async () => {
  const report = await readReportResponse(reply(minorBalance()), "balanceMinor", fallback);
  assert.equal(report.differenceMinor, 0);
  assert.equal(report.difference, 0);
  assert.equal(report.totalAssets, 950.49);
  assert.equal(report.liabilitiesAndEquity[0].amount, 0.5);
});

const profitCorruptions = [
  r => { r.currencyCode = "EUR"; },
  r => { r.minorUnitExponent = 0; },
  r => { r.revenue[0].amountMinor = 1250.5; },
  r => { r.revenue[0].amountMinor = "125050"; },
  r => { r.totalRevenueMinor++; },
  r => { r.totalExpensesMinor++; },
  r => { r.resultMinor++; },
  r => { delete r.resultMinor; }
];
profitCorruptions.forEach((corrupt, index) => test(`minor profit rejects contradictory payload ${index}`, async () => {
  const report = minorProfit();
  corrupt(report);
  await assert.rejects(readReportResponse(reply(report), "profitMinor", fallback), { message: fallback });
}));

const balanceCorruptions = [
  r => { r.currencyCode = "EUR"; },
  r => { r.assets[0].amountMinor = 950.49; },
  r => { r.totalAssetsMinor++; },
  r => { r.totalLiabilitiesAndEquityMinor++; },
  r => { r.differenceMinor = 1; },
  r => { r.liabilitiesAndEquity = "none"; }
];
balanceCorruptions.forEach((corrupt, index) => test(`minor balance rejects contradictory payload ${index}`, async () => {
  const report = minorBalance();
  corrupt(report);
  await assert.rejects(readReportResponse(reply(report), "balanceMinor", fallback), { message: fallback });
}));

function minorJournal() {
  return {
    periodFrom: "2026-01-01",
    periodTo: "2026-12-31",
    currencyCode: "SEK",
    minorUnitExponent: 2,
    entries: [
      {
        journalEntryId: "101",
        voucherDate: "2026-06-08",
        voucherNumber: "F-1",
        createdAt: "2026-06-08T08:00:00Z",
        accountNumber: "1510",
        accountName: "Kundfordringar",
        description: "Faktura 1",
        correctionOfVoucherNumber: null,
        voucherEvidenceId: null,
        debitMinor: 125050,
        creditMinor: 0
      },
      {
        journalEntryId: "102",
        voucherDate: "2026-06-08",
        voucherNumber: "F-1",
        createdAt: "2026-06-08T08:00:00Z",
        accountNumber: "3041",
        accountName: "Forsaljning 25%",
        description: "Faktura 1",
        correctionOfVoucherNumber: null,
        voucherEvidenceId: null,
        debitMinor: 0,
        creditMinor: 100040
      },
      {
        journalEntryId: "103",
        voucherDate: "2026-06-08",
        voucherNumber: "F-1",
        createdAt: "2026-06-08T08:00:00Z",
        accountNumber: "2611",
        accountName: "Utgaende moms 25%",
        description: "Faktura 1",
        correctionOfVoucherNumber: null,
        voucherEvidenceId: null,
        debitMinor: 0,
        creditMinor: 25010
      }
    ],
    debitTotalMinor: 125050,
    creditTotalMinor: 125050,
    differenceMinor: 0,
    voucherDifferences: []
  };
}

function minorGeneralLedger() {
  return {
    periodFrom: "2026-01-01",
    periodTo: "2026-12-31",
    currencyCode: "SEK",
    minorUnitExponent: 2,
    selectedAccountNumber: "1930",
    accounts: [
      {
        accountNumber: "1930",
        accountName: "Foretagskonto",
        openingBalanceMinor: 50000,
        periodDebitMinor: 125050,
        periodCreditMinor: 25025,
        closingBalanceMinor: 150025,
        entries: [
          {
            journalEntryId: "201",
            voucherDate: "2026-06-08",
            voucherNumber: "B-1",
            createdAt: "2026-06-08T09:00:00Z",
            correctionOfVoucherNumber: null,
            description: "Inbetalning",
            debitMinor: 125050,
            creditMinor: 0,
            runningBalanceMinor: 175050
          },
          {
            journalEntryId: "202",
            voucherDate: "2026-06-09",
            voucherNumber: "K-1",
            createdAt: "2026-06-09T09:00:00Z",
            correctionOfVoucherNumber: null,
            description: "Kvitto",
            debitMinor: 0,
            creditMinor: 25025,
            runningBalanceMinor: 150025
          }
        ]
      }
    ],
    accountCount: 1,
    entryCount: 2,
    periodDebitTotalMinor: 125050,
    periodCreditTotalMinor: 25025
  };
}

test("minor journal preserves exact ore and balanced totals", async () => {
  const report = await readReportResponse(reply(minorJournal()), "journalMinor", fallback);
  assert.equal(report.debitTotalMinor, 125050);
  assert.equal(report.creditTotalMinor, 125050);
  assert.equal(report.differenceMinor, 0);
  assert.equal(report.entries.length, 3);
  assert.equal(formatMinorAmount(report.entries[1].creditMinor, "sv").replace(/\s/g, " "), "1 000,40 SEK");
});

const journalCorruptions = [
  r => { r.currencyCode = "USD"; },
  r => { r.minorUnitExponent = 0; },
  r => { r.entries[0].debitMinor = 1250.5; },
  r => { r.entries[0].creditMinor = 1; },
  r => { r.entries[0].debitMinor = -1; },
  r => { r.debitTotalMinor += 1; },
  r => { r.differenceMinor = 1; },
  r => { r.voucherDifferences = [{ voucherNumber: "", differenceMinor: 1 }]; }
];
journalCorruptions.forEach((corrupt, index) => test(`minor journal rejects contradictory payload ${index}`, async () => {
  const report = minorJournal();
  corrupt(report);
  await assert.rejects(readReportResponse(reply(report), "journalMinor", fallback), { message: fallback });
}));

test("minor general ledger validates opening, running and closing balances in exact ore", async () => {
  const report = await readReportResponse(reply(minorGeneralLedger()), "generalLedgerMinor", fallback);
  assert.equal(report.accounts[0].openingBalanceMinor, 50000);
  assert.equal(report.accounts[0].closingBalanceMinor, 150025);
  assert.equal(report.accounts[0].entries[0].runningBalanceMinor, 175050);
  assert.equal(formatMinorAmount(report.accounts[0].closingBalanceMinor, "sv").replace(/\s/g, " "), "1 500,25 SEK");
});

const generalLedgerCorruptions = [
  r => { r.currencyCode = "EUR"; },
  r => { r.accountCount = 2; },
  r => { r.entryCount = 1; },
  r => { r.accounts[0].entries[0].runningBalanceMinor += 1; },
  r => { r.accounts[0].closingBalanceMinor += 1; },
  r => { r.accounts[0].periodDebitMinor += 1; },
  r => { r.periodCreditTotalMinor += 1; },
  r => { r.accounts[0].entries[0].creditMinor = 1; }
];
generalLedgerCorruptions.forEach((corrupt, index) => test(`minor general ledger rejects contradictory payload ${index}`, async () => {
  const report = minorGeneralLedger();
  corrupt(report);
  await assert.rejects(readReportResponse(reply(report), "generalLedgerMinor", fallback), { message: fallback });
}));

test("parseSekInputToMinor converts decimal SEK strings to exact integer ore without floats", () => {
  assert.equal(parseSekInputToMinor("1250.50"), 125050);
  assert.equal(parseSekInputToMinor("1250,50"), 125050);
  assert.equal(parseSekInputToMinor("1 250,5"), 125050);
  assert.equal(parseSekInputToMinor("0.01"), 1);
  assert.equal(parseSekInputToMinor("1000"), 100000);
  assert.equal(parseSekInputToMinor("12.345"), null);
  assert.equal(parseSekInputToMinor("-5"), null);
  assert.equal(parseSekInputToMinor(""), null);
  assert.equal(parseSekInputToMinor("abc"), null);
});
