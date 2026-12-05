package se.cloudshop.supplier;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PayablesAgingReport(
    LocalDate asOf,
    int invoiceCount,
    BigDecimal totalOutstanding,
    BigDecimal notDueOutstanding,
    BigDecimal overdueOutstanding,
    BigDecimal dueSoonOutstanding,
    BigDecimal noDueDateOutstanding,
    BigDecimal inputVatOutstanding,
    List<PayablesAgingBucket> buckets,
    List<PayablesAgingInvoice> invoices
) {
  /** Whole-kronor form, kept for callers and tests that build reports from integers. */
  public PayablesAgingReport(LocalDate asOf, int invoiceCount, int totalOutstanding, int notDueOutstanding,
      int overdueOutstanding, int dueSoonOutstanding, int noDueDateOutstanding, int inputVatOutstanding,
      List<PayablesAgingBucket> buckets, List<PayablesAgingInvoice> invoices) {
    this(asOf, invoiceCount, BigDecimal.valueOf(totalOutstanding), BigDecimal.valueOf(notDueOutstanding),
        BigDecimal.valueOf(overdueOutstanding), BigDecimal.valueOf(dueSoonOutstanding),
        BigDecimal.valueOf(noDueDateOutstanding), BigDecimal.valueOf(inputVatOutstanding), buckets, invoices);
  }
}
