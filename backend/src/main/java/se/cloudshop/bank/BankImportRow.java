package se.cloudshop.bank;

import java.time.LocalDate;

public record BankImportRow(String bankRowId, LocalDate date, String description, String reference, int amount, Long amountMinor) {
  public BankImportRow(String bankRowId, LocalDate date, String description, String reference, int amount) {
    this(bankRowId, date, description, reference, amount, null);
  }

  public long resolvedAmountMinor() {
    return amountMinor != null ? amountMinor : Math.multiplyExact((long) amount, 100L);
  }
}
