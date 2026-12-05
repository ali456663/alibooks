package se.cloudshop.bank;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BankReconciliationIssue(
    String severity,
    String issueType,
    LocalDate date,
    String reference,
    BigDecimal amount,
    String message
) {
  public BankReconciliationIssue(String severity, String issueType, LocalDate date, String reference, int amount, String message) {
    this(severity, issueType, date, reference, BigDecimal.valueOf(amount), message);
  }
}
