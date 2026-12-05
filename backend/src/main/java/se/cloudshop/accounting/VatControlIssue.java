package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Amounts are exact kronor with ore (two decimals) from the journal. */
public record VatControlIssue(
    String severity,
    String issueType,
    String voucherNumber,
    LocalDate voucherDate,
    BigDecimal salesNet,
    BigDecimal outputVat,
    BigDecimal expectedOutputVat,
    BigDecimal purchaseNet,
    BigDecimal inputVat,
    BigDecimal expectedMaxInputVat,
    BigDecimal difference,
    String message
) {
  /** Whole kronor, for callers that only have whole-krona amounts. */
  public VatControlIssue(String severity, String issueType, String voucherNumber, LocalDate voucherDate,
      int salesNet, int outputVat, int expectedOutputVat, int purchaseNet, int inputVat, int expectedMaxInputVat,
      int difference, String message) {
    this(severity, issueType, voucherNumber, voucherDate, BigDecimal.valueOf(salesNet), BigDecimal.valueOf(outputVat),
        BigDecimal.valueOf(expectedOutputVat), BigDecimal.valueOf(purchaseNet), BigDecimal.valueOf(inputVat),
        BigDecimal.valueOf(expectedMaxInputVat), BigDecimal.valueOf(difference), message);
  }
}
