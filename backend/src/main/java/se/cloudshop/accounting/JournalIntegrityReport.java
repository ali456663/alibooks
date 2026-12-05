package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record JournalIntegrityReport(
    LocalDate periodFrom,
    LocalDate periodTo,
    Instant generatedAt,
    int entryCount,
    int voucherCount,
    BigDecimal totalDebit,
    BigDecimal totalCredit,
    BigDecimal difference,
    int missingEvidenceCount,
    String firstChainHash,
    String finalChainHash,
    String periodFingerprint,
    List<JournalIntegrityLine> lines
) {
}
