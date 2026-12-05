package se.cloudshop.order;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.math.BigDecimal;
import java.time.LocalDate;

public record MarkInvoiceRefundRequest(
    LocalDate refundDate,
    @JsonDeserialize(using = StrictAmountDeserializer.class) BigDecimal refundAmount,
    String refundReference
) {
  public MarkInvoiceRefundRequest(LocalDate refundDate, Integer refundAmount, String refundReference) {
    this(refundDate, refundAmount == null ? null : BigDecimal.valueOf(refundAmount), refundReference);
  }
}
