package se.cloudshop.bank;

import java.time.LocalDate;

public record CreateBankReconciliationEntryRequest(
    String bankRowId,
    LocalDate date,
    String description,
    String reference,
    int amount,
    Long amountMinor,
    String type,
    String status,
    String matchLabel
) {
  public CreateBankReconciliationEntryRequest(
      String bankRowId,
      LocalDate date,
      String description,
      String reference,
      int amount,
      String type,
      String status,
      String matchLabel
  ) {
    this(bankRowId, date, description, reference, amount, null, type, status, matchLabel);
  }

  public long resolvedAmountMinor() {
    return amountMinor != null ? amountMinor : Math.multiplyExact((long) amount, 100L);
  }
}
