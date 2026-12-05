package se.cloudshop.supplier;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code paidAmount} in kronor with at most two decimals; null pays the remaining amount. */
public record UpdateSupplierInvoiceStatusRequest(
    String status,
    LocalDate paidAt,
    BigDecimal paidAmount,
    String paymentReference
) {
  public UpdateSupplierInvoiceStatusRequest(String status, LocalDate paidAt, int paidAmount, String paymentReference) {
    this(status, paidAt, BigDecimal.valueOf(paidAmount), paymentReference);
  }
}
