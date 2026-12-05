package se.cloudshop.expense;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Amounts in kronor with at most two decimals (ore); more decimals are refused, never rounded. */
public record CreateExpenseRequest(
    LocalDate expenseDate,
    String description,
    BigDecimal netAmount,
    BigDecimal vatAmount,
    String category,
    String paidFrom,
    se.cloudshop.bank.BankImportRow bankRow
) {
  public CreateExpenseRequest(LocalDate expenseDate, String description, int netAmount, int vatAmount, String category, String paidFrom,
      se.cloudshop.bank.BankImportRow bankRow) {
    this(expenseDate, description, BigDecimal.valueOf(netAmount), BigDecimal.valueOf(vatAmount), category, paidFrom, bankRow);
  }

  public CreateExpenseRequest(LocalDate expenseDate, String description, int netAmount, int vatAmount, String category, String paidFrom) {
    this(expenseDate, description, netAmount, vatAmount, category, paidFrom, null);
  }
}
