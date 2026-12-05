package se.cloudshop.accounting;

import java.time.LocalDate;

public record CreateStripePayoutRequest(
    LocalDate payoutDate,
    int grossAmount,
    int feeAmount,
    Long grossAmountMinor,
    Long feeAmountMinor,
    String reference
) {
  public CreateStripePayoutRequest(LocalDate payoutDate, int grossAmount, int feeAmount, String reference) {
    this(payoutDate, grossAmount, feeAmount, null, null, reference);
  }

  public long resolvedGrossAmountMinor() {
    return grossAmountMinor != null ? grossAmountMinor : Math.multiplyExact((long) grossAmount, 100L);
  }

  public long resolvedFeeAmountMinor() {
    return feeAmountMinor != null ? feeAmountMinor : Math.multiplyExact((long) feeAmount, 100L);
  }
}
