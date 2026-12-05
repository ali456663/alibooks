package se.cloudshop.bank;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BankReconciliationReport(
    LocalDate periodFrom,
    LocalDate periodTo,
    int journalEntryCount,
    int bankRowCount,
    int bookedBankRowCount,
    int skippedBankRowCount,
    BigDecimal ledgerMovement,
    BigDecimal reconciledMovement,
    BigDecimal difference,
    int criticalIssueCount,
    int warningIssueCount,
    List<BankReconciliationIssue> issues
) {
  /** Whole-kronor form, kept for callers and tests that build reports from integers. */
  public BankReconciliationReport(LocalDate periodFrom, LocalDate periodTo, int journalEntryCount, int bankRowCount,
      int bookedBankRowCount, int skippedBankRowCount, int ledgerMovement, int reconciledMovement, int difference,
      int criticalIssueCount, int warningIssueCount, List<BankReconciliationIssue> issues) {
    this(periodFrom, periodTo, journalEntryCount, bankRowCount, bookedBankRowCount, skippedBankRowCount,
        BigDecimal.valueOf(ledgerMovement), BigDecimal.valueOf(reconciledMovement), BigDecimal.valueOf(difference),
        criticalIssueCount, warningIssueCount, issues);
  }
}
