package se.cloudshop.supplier;

import java.time.LocalDate;

public record UpdateSupplierInvoiceStatusRequest(
    String status,
    LocalDate paidAt,
    Integer paidAmount,
    Long paidAmountMinor,
    String paymentReference
) {
  public UpdateSupplierInvoiceStatusRequest(String status, LocalDate paidAt, Integer paidAmount, String paymentReference) {
    this(status, paidAt, paidAmount, null, paymentReference);
  }

  public Long resolvedPaidAmountMinor() {
    if (paidAmountMinor != null) {
      return paidAmountMinor;
    }
    return paidAmount == null ? null : Math.multiplyExact((long) paidAmount, 100L);
  }
}
