package se.cloudshop.accounting;

import java.time.LocalDate;

public record CreateManualJournalEntryRequest(
    LocalDate voucherDate,
    String description,
    String debitAccountNumber,
    String creditAccountNumber,
    int amount,
    Long amountMinor
) {
  public CreateManualJournalEntryRequest(
      LocalDate voucherDate,
      String description,
      String debitAccountNumber,
      String creditAccountNumber,
      int amount
  ) {
    this(voucherDate, description, debitAccountNumber, creditAccountNumber, amount, null);
  }

  public long resolvedAmountMinor() {
    if (amountMinor != null) {
      return amountMinor;
    }
    return Math.multiplyExact((long) amount, 100L);
  }
}
