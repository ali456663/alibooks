package se.cloudshop.accounting;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record JournalIntegrityReport(
    LocalDate periodFrom,
    LocalDate periodTo,
    Instant generatedAt,
    int entryCount,
    int voucherCount,
    int totalDebit,
    int totalCredit,
    int difference,
    int missingEvidenceCount,
    String firstChainHash,
    String finalChainHash,
    String periodFingerprint,
    List<JournalIntegrityLine> lines,
    long totalDebitMinor,
    long totalCreditMinor,
    long differenceMinor
) {
  public JournalIntegrityReport(
      LocalDate periodFrom,
      LocalDate periodTo,
      Instant generatedAt,
      int entryCount,
      int voucherCount,
      int totalDebit,
      int totalCredit,
      int difference,
      int missingEvidenceCount,
      String firstChainHash,
      String finalChainHash,
      String periodFingerprint,
      List<JournalIntegrityLine> lines
  ) {
    this(periodFrom, periodTo, generatedAt, entryCount, voucherCount, totalDebit, totalCredit, difference,
        missingEvidenceCount, firstChainHash, finalChainHash, periodFingerprint, lines,
        Math.multiplyExact((long) totalDebit, 100L),
        Math.multiplyExact((long) totalCredit, 100L),
        Math.multiplyExact((long) difference, 100L));
  }
}
