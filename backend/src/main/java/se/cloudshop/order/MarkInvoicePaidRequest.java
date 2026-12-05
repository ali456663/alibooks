package se.cloudshop.order;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.LocalDate;

public record MarkInvoicePaidRequest(
    LocalDate paymentDate,
    @JsonDeserialize(using = WholeKronaAmountDeserializer.class) Integer paidAmount,
    Long paidAmountMinor,
    String paymentReference,
    se.cloudshop.bank.BankImportRow bankRow
) {
  public MarkInvoicePaidRequest(LocalDate paymentDate, Integer paidAmount, String paymentReference) {
    this(paymentDate, paidAmount, null, paymentReference, null);
  }

  public MarkInvoicePaidRequest(LocalDate paymentDate, Integer paidAmount, String paymentReference, se.cloudshop.bank.BankImportRow bankRow) {
    this(paymentDate, paidAmount, null, paymentReference, bankRow);
  }

  public Long resolvedPaidAmountMinor() {
    if (paidAmountMinor != null) {
      return paidAmountMinor;
    }
    return paidAmount == null ? null : Math.multiplyExact((long) paidAmount, 100L);
  }
}
