package se.cloudshop.accounting;

import java.time.Instant;
import java.time.LocalDate;

public record SieExportReceipt(
    LocalDate periodFrom,
    LocalDate periodTo,
    Instant generatedAt,
    String companyName,
    boolean exportReady,
    String message,
    int voucherCount,
    int entryCount,
    int accountCount,
    int totalDebit,
    int totalCredit,
    int difference,
    int criticalIssueCount,
    int warningIssueCount,
    int unbalancedVoucherCount,
    int missingEvidenceCount,
    String periodFingerprint,
    String finalChainHash,
    String exportControlHash,
    long totalDebitMinor,
    long totalCreditMinor,
    long differenceMinor
) {
  public SieExportReceipt(
      LocalDate periodFrom,
      LocalDate periodTo,
      Instant generatedAt,
      String companyName,
      boolean exportReady,
      String message,
      int voucherCount,
      int entryCount,
      int accountCount,
      int totalDebit,
      int totalCredit,
      int difference,
      int criticalIssueCount,
      int warningIssueCount,
      int unbalancedVoucherCount,
      int missingEvidenceCount,
      String periodFingerprint,
      String finalChainHash,
      String exportControlHash
  ) {
    this(periodFrom, periodTo, generatedAt, companyName, exportReady, message,
        voucherCount, entryCount, accountCount, totalDebit, totalCredit, difference,
        criticalIssueCount, warningIssueCount, unbalancedVoucherCount, missingEvidenceCount,
        periodFingerprint, finalChainHash, exportControlHash,
        Math.multiplyExact((long) totalDebit, 100L),
        Math.multiplyExact((long) totalCredit, 100L),
        Math.multiplyExact((long) difference, 100L));
  }
}
