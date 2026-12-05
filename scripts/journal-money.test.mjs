import assert from "node:assert/strict";
import test from "node:test";
import { addMoney, formatKronor, normalizeJournalEntries, parseOreInput, toMinor } from "../frontend/src/lib/journal-money.js";

const entry = (fields) => ({ voucherNumber: "V-1", accountNumber: "1930", ...fields });

test("journal amounts come from the exact ore fields", () => {
  const [debit, credit] = normalizeJournalEntries([
    entry({ debitMinor: 12_505, creditMinor: 0 }),
    entry({ debit: 0, credit: 125.05, debitMinor: 0, creditMinor: 12_505 })
  ]);
  assert.equal(debit.debit, 125.05);
  assert.equal(credit.credit, 125.05);
});

test("journal entries with missing, negative, two-sided or contradictory amounts are refused", () => {
  for (const bad of [
    entry({ debit: 1, credit: 0 }),
    entry({ debitMinor: -1, creditMinor: 0 }),
    entry({ debitMinor: 1, creditMinor: 1 }),
    entry({ debitMinor: 1.5, creditMinor: 0 }),
    entry({ debit: 2, debitMinor: 100, creditMinor: 0 }),
    entry({ debitMinor: 100, creditMinor: 0, currencyCode: "EUR" })
  ]) {
    assert.throws(() => normalizeJournalEntries([bad]), /V-1/);
  }
  assert.throws(() => normalizeJournalEntries(null));
});

test("money sums are exact in ore so balance checks with === hold", () => {
  assert.equal(0.1 + 0.2 === 0.3, false);
  assert.equal(addMoney(0.1, 0.2), 0.3);
  const rows = Array.from({ length: 1000 }, () => 0.01);
  assert.equal(rows.reduce((sum, value) => addMoney(sum, value), 0), 10);
  assert.equal(addMoney(1250.5, -1250.49), 0.01);
  assert.equal(toMinor(addMoney(0.07, 0.01)), 8);
  assert.throws(() => addMoney(Number.MAX_SAFE_INTEGER, 1));
});

test("kronor are shown with ore", () => {
  assert.equal(formatKronor(1234.5, "sv").replace(/\s/g, " "), "1 234,50 SEK");
  assert.equal(formatKronor(-0.01, "sv").replace(/[\s−]/g, (c) => (c === "−" ? "-" : " ")), "-0,01 SEK");
});

test("typed kronor become exact ore, and a third decimal is refused instead of rounded", () => {
  assert.equal(parseOreInput("1250.50"), 125050);
  assert.equal(parseOreInput("1250,5"), 125050);
  assert.equal(parseOreInput(" 100.25 "), 10025);
  assert.equal(parseOreInput("0.01"), 1);
  assert.equal(parseOreInput(""), 0);
  assert.equal(parseOreInput(1250.5), 125050);
  assert.equal(parseOreInput("1250.505"), null);
  assert.equal(parseOreInput("-5"), null);
  assert.equal(parseOreInput("1e3"), null);
  assert.equal(parseOreInput("12 50"), null);
  assert.equal(parseOreInput("2147483647.00"), 214748364700);
  assert.equal(parseOreInput("2147483647.01"), null);
});
