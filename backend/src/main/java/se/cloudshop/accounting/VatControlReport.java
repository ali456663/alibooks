package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Amounts are exact kronor with ore (two decimals) from the journal. */
public record VatControlReport(
    LocalDate periodFrom,
    LocalDate periodTo,
    int voucherCount,
    BigDecimal totalSalesNet,
    BigDecimal totalOutputVat,
    BigDecimal expectedOutputVat,
    BigDecimal outputVatDifference,
    BigDecimal totalPurchaseNet,
    BigDecimal totalInputVat,
    BigDecimal expectedMaxInputVat,
    BigDecimal vatToPay,
    int criticalIssueCount,
    int warningIssueCount,
    List<VatControlIssue> issues
) {
  /** Whole kronor, for callers that only have whole-krona amounts. */
  public VatControlReport(LocalDate periodFrom, LocalDate periodTo, int voucherCount, int totalSalesNet,
      int totalOutputVat, int expectedOutputVat, int outputVatDifference, int totalPurchaseNet, int totalInputVat,
      int expectedMaxInputVat, int vatToPay, int criticalIssueCount, int warningIssueCount, List<VatControlIssue> issues) {
    this(periodFrom, periodTo, voucherCount, BigDecimal.valueOf(totalSalesNet), BigDecimal.valueOf(totalOutputVat),
        BigDecimal.valueOf(expectedOutputVat), BigDecimal.valueOf(outputVatDifference), BigDecimal.valueOf(totalPurchaseNet),
        BigDecimal.valueOf(totalInputVat), BigDecimal.valueOf(expectedMaxInputVat), BigDecimal.valueOf(vatToPay),
        criticalIssueCount, warningIssueCount, issues);
  }
}
