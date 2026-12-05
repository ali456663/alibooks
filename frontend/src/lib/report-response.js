const contracts = {
  profit: { amounts: ["totalRevenue", "totalExpenses", "result"], rows: ["revenue", "expenses"] },
  balance: { amounts: ["totalAssets", "totalLiabilitiesAndEquity", "difference"], rows: ["assets", "liabilitiesAndEquity"] },
  vat: { amounts: ["outputVat", "inputVat", "vatToPay"], rows: [] },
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
  vatMinor: {
    amounts: ["salesBase25Minor", "outputVat25Minor", "salesBase12Minor", "outputVat12Minor", "salesBase6Minor", "outputVat6Minor", "outputVatMinor", "inputVatMinor", "vatToPayMinor"],
    rows: []
  },
  trialMinor: {
    amounts: ["openingDebitTotalMinor", "openingCreditTotalMinor", "periodDebitTotalMinor", "periodCreditTotalMinor", "closingDebitTotalMinor", "closingCreditTotalMinor", "differenceMinor"],
    rows: ["lines"],
    rowAmounts: ["openingDebitMinor", "openingCreditMinor", "periodDebitMinor", "periodCreditMinor", "closingDebitMinor", "closingCreditMinor"]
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
    for (const field of contract.amounts) result[field.replace("Minor", "")] = data[field] / 100;
    return result;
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

function validMinorVat(data) {
  if (data.currencyCode !== "SEK" || data.minorUnitExponent !== 2 || typeof data.settled !== "boolean") return false;
  const output = BigInt(data.outputVat25Minor) + BigInt(data.outputVat12Minor) + BigInt(data.outputVat6Minor);
  return output === BigInt(data.outputVatMinor)
    && output - BigInt(data.inputVatMinor) === BigInt(data.vatToPayMinor);
}
