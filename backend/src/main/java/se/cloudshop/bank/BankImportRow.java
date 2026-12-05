package se.cloudshop.bank;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One bank statement row. Amount is signed kronor with at most two decimals (ore). */
public record BankImportRow(String bankRowId, LocalDate date, String description, String reference, BigDecimal amount) {
  public BankImportRow(String bankRowId, LocalDate date, String description, String reference, int amount) {
    this(bankRowId, date, description, reference, BigDecimal.valueOf(amount));
  }

  /** Exact ore, or 400 when the amount is absent or has more than two decimals. */
  public long amountMinor() {
    return se.cloudshop.money.RequestMoney.minor(amount, "Bank amount");
  }
}
