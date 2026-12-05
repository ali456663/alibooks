import { formatMinorAmount } from "./minor-money.js";

// Journal rows from the API carry exact amounts in ore (debitMinor/creditMinor).
// Older views read debit/credit in kronor; those fields are derived here from the
// ore so they can never disagree with the stored amount.
export function normalizeJournalEntries(entries) {
  if (!Array.isArray(entries)) throw new Error("Journal entries must be a list.");
  return entries.map(normalizeJournalEntry);
}

function normalizeJournalEntry(entry) {
  if (!entry || typeof entry !== "object") throw new Error("Invalid journal entry.");
  const { debitMinor, creditMinor } = entry;
  if (!Number.isSafeInteger(debitMinor) || !Number.isSafeInteger(creditMinor)
      || debitMinor < 0 || creditMinor < 0 || (debitMinor > 0 && creditMinor > 0)
      || (entry.currencyCode !== undefined && entry.currencyCode !== "SEK")) {
    throw new Error(`Journal entry ${entry.voucherNumber || entry.id || ""} has invalid amounts.`.replace("  ", " "));
  }
  for (const [legacy, minor] of [["debit", debitMinor], ["credit", creditMinor]]) {
    const value = entry[legacy];
    if (value !== undefined && value !== null && toMinor(value) !== minor) {
      throw new Error(`Journal entry ${entry.voucherNumber || entry.id || ""} has contradictory amounts.`.replace("  ", " "));
    }
  }
  return { ...entry, debit: debitMinor / 100, credit: creditMinor / 100 };
}

// Converts a kronor amount with at most two decimals to exact ore.
export function toMinor(amount) {
  const value = Number(amount || 0);
  if (!Number.isFinite(value)) throw new Error("Invalid money amount.");
  const minor = Math.round(value * 100);
  if (!Number.isSafeInteger(minor)) throw new Error("Money amount is outside the safe range.");
  return minor;
}

// Parses a typed kronor amount with at most two decimals (comma or point) into
// exact ore. Empty input is 0; anything else, including a third decimal, is null
// so the caller refuses it instead of rounding.
export function parseOreInput(value) {
  const text = String(value ?? "").trim().replace(",", ".");
  if (text === "") return 0;
  const match = /^(\d+)(?:\.(\d{1,2}))?$/.exec(text);
  if (!match) return null;
  const minor = Number(match[1]) * 100 + Number((match[2] || "").padEnd(2, "0"));
  return Number.isSafeInteger(minor) && minor <= 214748364700 ? minor : null;
}

// Adds kronor amounts exactly in ore, so 0.1 + 0.2 is 0.3 and balance checks
// with === stay reliable.
export function addMoney(...amounts) {
  let total = 0;
  for (const amount of amounts) {
    total += toMinor(amount);
    if (!Number.isSafeInteger(total)) throw new Error("Money total is outside the safe range.");
  }
  return total / 100;
}

export function formatKronor(amount, language = "sv") {
  return formatMinorAmount(toMinor(amount), language);
}
