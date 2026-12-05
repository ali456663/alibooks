const contracts = {
  profit: { amounts: ["totalRevenue", "totalExpenses", "result"], rows: ["revenue", "expenses"] },
  balance: { amounts: ["totalAssets", "totalLiabilitiesAndEquity", "difference"], rows: ["assets", "liabilitiesAndEquity"] },
  vat: { amounts: ["outputVat", "inputVat", "vatToPay"], rows: [] },
  vatMinor: {
    amounts: ["salesBase25Minor", "outputVat25Minor", "salesBase12Minor", "outputVat12Minor",
      "salesBase6Minor", "outputVat6Minor", "outputVatMinor", "inputVatMinor", "vatToPayMinor"],
    rows: []
  },
  trial: {
    amounts: ["openingDebitTotal", "openingCreditTotal", "periodDebitTotal", "periodCreditTotal", "closingDebitTotal", "closingCreditTotal", "difference"],
    rows: ["lines"],
    rowAmounts: ["openingDebit", "openingCredit", "periodDebit", "periodCredit", "closingDebit", "closingCredit"]
  },
  profitMinor: {
    amounts: ["totalRevenueMinor", "totalExpensesMinor", "resultMinor"],
    rows: ["revenue", "expenses"],
    rowAmounts: ["amountMinor"]
  },
  balanceMinor: {
    amounts: ["totalAssetsMinor", "totalLiabilitiesAndEquityMinor", "differenceMinor"],
    rows: ["assets", "liabilitiesAndEquity"],
    rowAmounts: ["amountMinor"]
  },
  trialMinor: {
    amounts: ["openingDebitTotalMinor", "openingCreditTotalMinor", "periodDebitTotalMinor", "periodCreditTotalMinor", "closingDebitTotalMinor", "closingCreditTotalMinor", "differenceMinor"],
    rows: ["lines"],
    rowAmounts: ["openingDebitMinor", "openingCreditMinor", "periodDebitMinor", "periodCreditMinor", "closingDebitMinor", "closingCreditMinor"]
  },
  journalMinor: {
    amounts: ["debitTotalMinor", "creditTotalMinor", "differenceMinor"],
    rows: ["entries"],
    rowAmounts: ["debitMinor", "creditMinor"]
  },
  generalLedgerMinor: {
    amounts: ["accountCount", "entryCount", "periodDebitTotalMinor", "periodCreditTotalMinor"],
    rows: ["accounts"],
    rowAmounts: ["openingBalanceMinor", "periodDebitMinor", "periodCreditMinor", "closingBalanceMinor"]
  }
};

export async function readReportResponse(response, kind, fallback) {
  const data = await response.json();
  if (!response.ok) {
    const message = [data?.message, data?.detail, data?.error].find(value => typeof value === "string" && value.trim());
    throw new Error(message || fallback);
  }
  const contract = contracts[kind];
  if (!contract) throw new Error(fallback);
  const rowAmounts = contract.rowAmounts || ["amount"];
  const valid = data && typeof data === "object" && !Array.isArray(data)
    && contract.amounts.every(field => Number.isSafeInteger(data[field]))
    && contract.rows.every(field => Array.isArray(data[field]) && data[field].every(row =>
      row && typeof row.accountNumber === "string" && typeof row.accountName === "string"
      && rowAmounts.every(amount => Number.isSafeInteger(row[amount]))));
  if (!valid || (kind === "trialMinor" && !validMinorTrial(data))) throw new Error(fallback);
  if (kind === "profitMinor") {
    if (!validMinorProfit(data)) throw new Error(fallback);
    return withKronorFields(data, contract, { totalRevenueMinor: "totalRevenue", totalExpensesMinor: "totalExpenses", resultMinor: "result" });
  }
  if (kind === "balanceMinor") {
    if (!validMinorBalance(data)) throw new Error(fallback);
    return withKronorFields(data, contract, { totalAssetsMinor: "totalAssets", totalLiabilitiesAndEquityMinor: "totalLiabilitiesAndEquity", differenceMinor: "difference" });
  }
  if (kind === "vatMinor") {
    if (!validMinorVat(data)) throw new Error(fallback);
    const result = { ...data };
    for (const field of contract.amounts) result[field.replace(/Minor$/, "")] = data[field] / 100;
    return result;
  }
  if (kind === "journalMinor") {
    if (!validMinorJournal(data)) throw new Error(fallback);
    return data;
  }
  if (kind === "generalLedgerMinor") {
    if (!validMinorGeneralLedger(data)) throw new Error(fallback);
    return data;
  }
  return data;
}

// Exact ore stay in the *Minor fields. The kronor fields keep older views working;
// they are for display and comparisons only, never for summing money.
function withKronorFields(data, contract, totals) {
  const result = { ...data };
  for (const [minorField, kronorField] of Object.entries(totals)) result[kronorField] = data[minorField] / 100;
  for (const rowsField of contract.rows) {
    result[rowsField] = data[rowsField].map(row => ({ ...row, amount: row.amountMinor / 100 }));
  }
  return result;
}

function sumMinor(rows) {
  return rows.reduce((sum, row) => sum + BigInt(row.amountMinor), 0n);
}

function validMinorProfit(data) {
  if (data.currencyCode !== "SEK" || data.minorUnitExponent !== 2) return false;
  return sumMinor(data.revenue) === BigInt(data.totalRevenueMinor)
    && sumMinor(data.expenses) === BigInt(data.totalExpensesMinor)
    && BigInt(data.totalRevenueMinor) - BigInt(data.totalExpensesMinor) === BigInt(data.resultMinor);
}

function validMinorBalance(data) {
  if (data.currencyCode !== "SEK" || data.minorUnitExponent !== 2) return false;
  return sumMinor(data.assets) === BigInt(data.totalAssetsMinor)
    && sumMinor(data.liabilitiesAndEquity) === BigInt(data.totalLiabilitiesAndEquityMinor)
    && BigInt(data.totalAssetsMinor) - BigInt(data.totalLiabilitiesAndEquityMinor) === BigInt(data.differenceMinor);
}

function validMinorVat(data) {
  if (data.currencyCode !== "SEK" || data.minorUnitExponent !== 2 || typeof data.settled !== "boolean") return false;
  if (data.periodFrom != null && typeof data.periodFrom !== "string") return false;
  if (data.periodTo != null && typeof data.periodTo !== "string") return false;
  return BigInt(data.outputVat25Minor) + BigInt(data.outputVat12Minor) + BigInt(data.outputVat6Minor)
      === BigInt(data.outputVatMinor)
    && BigInt(data.outputVatMinor) - BigInt(data.inputVatMinor) === BigInt(data.vatToPayMinor);
}

function validMinorTrial(data) {
  if (data.currencyCode !== "SEK" || data.minorUnitExponent !== 2) return false;
  const fields = contracts.trialMinor.rowAmounts;
  const accounts = new Set();
  for (const line of data.lines) {
    if (!line.accountNumber.trim() || accounts.has(line.accountNumber)
        || fields.some(field => line[field] < 0)
        || (line.openingDebitMinor > 0 && line.openingCreditMinor > 0)
        || (line.closingDebitMinor > 0 && line.closingCreditMinor > 0)) return false;
    accounts.add(line.accountNumber);
    const opening = BigInt(line.openingDebitMinor) - BigInt(line.openingCreditMinor);
    const movement = BigInt(line.periodDebitMinor) - BigInt(line.periodCreditMinor);
    const closing = BigInt(line.closingDebitMinor) - BigInt(line.closingCreditMinor);
    if (opening + movement !== closing) return false;
  }
  for (const field of fields) {
    const total = data.lines.reduce((sum, line) => sum + BigInt(line[field]), 0n);
    if (total !== BigInt(data[field.replace("Minor", "TotalMinor")])) return false;
  }
  return BigInt(data.closingDebitTotalMinor) - BigInt(data.closingCreditTotalMinor) === BigInt(data.differenceMinor);
}

function validMinorJournal(data) {
  if (data.currencyCode !== "SEK" || data.minorUnitExponent !== 2) return false;
  if (data.periodFrom != null && typeof data.periodFrom !== "string") return false;
  if (data.periodTo != null && typeof data.periodTo !== "string") return false;
  if (!Array.isArray(data.voucherDifferences)) return false;
  for (const diff of data.voucherDifferences) {
    if (!diff || typeof diff.voucherNumber !== "string" || !diff.voucherNumber.trim()
        || !Number.isSafeInteger(diff.differenceMinor)) return false;
  }
  let debitTotal = 0n;
  let creditTotal = 0n;
  for (const entry of data.entries) {
    if (typeof entry.voucherNumber !== "string" || !entry.voucherNumber.trim()
        || !entry.accountNumber.trim()
        || entry.debitMinor < 0 || entry.creditMinor < 0
        || (entry.debitMinor > 0 && entry.creditMinor > 0)) return false;
    debitTotal += BigInt(entry.debitMinor);
    creditTotal += BigInt(entry.creditMinor);
  }
  return debitTotal === BigInt(data.debitTotalMinor)
    && creditTotal === BigInt(data.creditTotalMinor)
    && debitTotal - creditTotal === BigInt(data.differenceMinor);
}

function validMinorGeneralLedger(data) {
  if (data.currencyCode !== "SEK" || data.minorUnitExponent !== 2) return false;
  if (data.periodFrom != null && typeof data.periodFrom !== "string") return false;
  if (data.periodTo != null && typeof data.periodTo !== "string") return false;
  if (data.selectedAccountNumber != null && typeof data.selectedAccountNumber !== "string") return false;
  if (data.accounts.length !== data.accountCount) return false;
  let entryCount = 0;
  let totalDebit = 0n;
  let totalCredit = 0n;
  const accounts = new Set();
  for (const account of data.accounts) {
    if (!account.accountNumber.trim() || accounts.has(account.accountNumber)
        || !Array.isArray(account.entries)
        || account.periodDebitMinor < 0 || account.periodCreditMinor < 0) return false;
    accounts.add(account.accountNumber);
    let periodDebit = 0n;
    let periodCredit = 0n;
    let running = BigInt(account.openingBalanceMinor);
    for (const entry of account.entries) {
      if (!entry || typeof entry.voucherNumber !== "string" || !entry.voucherNumber.trim()
          || !Number.isSafeInteger(entry.debitMinor) || !Number.isSafeInteger(entry.creditMinor)
          || !Number.isSafeInteger(entry.runningBalanceMinor)
          || entry.debitMinor < 0 || entry.creditMinor < 0
          || (entry.debitMinor > 0 && entry.creditMinor > 0)) return false;
      periodDebit += BigInt(entry.debitMinor);
      periodCredit += BigInt(entry.creditMinor);
      running += BigInt(entry.debitMinor) - BigInt(entry.creditMinor);
      if (running !== BigInt(entry.runningBalanceMinor)) return false;
      entryCount += 1;
    }
    if (periodDebit !== BigInt(account.periodDebitMinor)
        || periodCredit !== BigInt(account.periodCreditMinor)
        || running !== BigInt(account.closingBalanceMinor)) return false;
    totalDebit += periodDebit;
    totalCredit += periodCredit;
  }
  return entryCount === data.entryCount
    && totalDebit === BigInt(data.periodDebitTotalMinor)
    && totalCredit === BigInt(data.periodCreditTotalMinor);
}
