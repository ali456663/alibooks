package se.cloudshop.expense;

import java.time.LocalDate;

public record CreateExpenseRequest(
    LocalDate expenseDate,
    String description,
    int netAmount,
    int vatAmount,
    String category,
    String paidFrom,
    se.cloudshop.bank.BankImportRow bankRow,
    Long netAmountMinor,
    Long vatAmountMinor
) {
  public CreateExpenseRequest(LocalDate expenseDate, String description, int netAmount, int vatAmount, String category, String paidFrom) {
    this(expenseDate, description, netAmount, vatAmount, category, paidFrom, null, null, null);
  }

  public CreateExpenseRequest(LocalDate expenseDate, String description, int netAmount, int vatAmount, String category, String paidFrom, se.cloudshop.bank.BankImportRow bankRow) {
    this(expenseDate, description, netAmount, vatAmount, category, paidFrom, bankRow, null, null);
  }

  public long resolvedNetAmountMinor() {
    return netAmountMinor != null ? netAmountMinor : Math.multiplyExact((long) netAmount, 100L);
  }

  public long resolvedVatAmountMinor() {
    return vatAmountMinor != null ? vatAmountMinor : Math.multiplyExact((long) vatAmount, 100L);
  }
}
