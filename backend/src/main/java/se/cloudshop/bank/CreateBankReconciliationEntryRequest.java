package se.cloudshop.bank;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateBankReconciliationEntryRequest(
    String bankRowId,
    LocalDate date,
    String description,
    String reference,
    BigDecimal amount,
    String type,
    String status,
    String matchLabel
) {
  public CreateBankReconciliationEntryRequest(String bankRowId, LocalDate date, String description, String reference,
      int amount, String type, String status, String matchLabel) {
    this(bankRowId, date, description, reference, BigDecimal.valueOf(amount), type, status, matchLabel);
  }
}
