package se.cloudshop.order;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.math.BigDecimal;
import java.time.LocalDate;

public record MarkInvoicePaidRequest(
    LocalDate paymentDate,
    @JsonDeserialize(using = StrictAmountDeserializer.class) BigDecimal paidAmount,
    String paymentReference,
    se.cloudshop.bank.BankImportRow bankRow
) {
  public MarkInvoicePaidRequest(LocalDate paymentDate, Integer paidAmount, String paymentReference) {
    this(paymentDate, paidAmount == null ? null : BigDecimal.valueOf(paidAmount), paymentReference, null);
  }

  public MarkInvoicePaidRequest(LocalDate paymentDate, BigDecimal paidAmount, String paymentReference) {
    this(paymentDate, paidAmount, paymentReference, null);
  }
}
