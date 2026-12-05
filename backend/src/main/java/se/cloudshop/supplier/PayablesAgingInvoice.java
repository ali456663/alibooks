package se.cloudshop.supplier;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PayablesAgingInvoice(
    Long invoiceId,
    String supplierName,
    String supplierEmail,
    String supplierOrgNumber,
    LocalDate invoiceDate,
    LocalDate dueDate,
    String status,
    String reference,
    String description,
    String category,
    BigDecimal netAmount,
    BigDecimal vatAmount,
    BigDecimal totalAmount,
    BigDecimal remainingAmount,
    int daysOverdue,
    String bucketKey,
    String bucketTitle,
    boolean paymentRecommended
) {
  /** Exact remaining amount in ore, for sums that must not round. */
  public long remainingAmountMinor() {
    return remainingAmount.movePointRight(2).longValueExact();
  }

  public long vatAmountMinor() {
    return vatAmount.movePointRight(2).longValueExact();
  }
}
