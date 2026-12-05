package se.cloudshop.order;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.LocalDate;

public record MarkInvoiceRefundRequest(
    LocalDate refundDate,
    @JsonDeserialize(using = WholeKronaAmountDeserializer.class) Integer refundAmount,
    Long refundAmountMinor,
    String refundReference
) {
  public MarkInvoiceRefundRequest(LocalDate refundDate, Integer refundAmount, String refundReference) {
    this(refundDate, refundAmount, null, refundReference);
  }

  public Long resolvedRefundAmountMinor() {
    if (refundAmountMinor != null) {
      return refundAmountMinor;
    }
    return refundAmount == null ? null : Math.multiplyExact((long) refundAmount, 100L);
  }
}
