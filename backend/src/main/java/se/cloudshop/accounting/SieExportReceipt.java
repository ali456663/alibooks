package se.cloudshop.accounting;

import java.math.BigDecimal;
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
    BigDecimal totalDebit,
    BigDecimal totalCredit,
    BigDecimal difference,
    int criticalIssueCount,
    int warningIssueCount,
    int unbalancedVoucherCount,
    int missingEvidenceCount,
    String periodFingerprint,
    String finalChainHash,
    String exportControlHash
) {
}
