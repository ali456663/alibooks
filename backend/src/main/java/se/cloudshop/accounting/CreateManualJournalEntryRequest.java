package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** amount is in kronor with at most two decimals (ore). */
public record CreateManualJournalEntryRequest(
    LocalDate voucherDate,
    String description,
    String debitAccountNumber,
    String creditAccountNumber,
    BigDecimal amount
) {
  public CreateManualJournalEntryRequest(LocalDate voucherDate, String description, String debitAccountNumber,
      String creditAccountNumber, int amount) {
    this(voucherDate, description, debitAccountNumber, creditAccountNumber, BigDecimal.valueOf(amount));
  }
}
