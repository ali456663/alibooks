package se.cloudshop.accounting;

import java.time.LocalDate;

public record CreateOwnerTransactionRequest(
    String type,
    LocalDate date,
    int amount,
    Long amountMinor,
    String description,
    String reference
) {
  public CreateOwnerTransactionRequest(String type, LocalDate date, int amount, String description, String reference) {
    this(type, date, amount, null, description, reference);
  }

  public long resolvedAmountMinor() {
    return amountMinor != null ? amountMinor : Math.multiplyExact((long) amount, 100L);
  }
}
