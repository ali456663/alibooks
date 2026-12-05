package se.cloudshop.accounting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.math.BigDecimal;
import java.time.LocalDate;
import se.cloudshop.order.StrictAmountDeserializer;

/** Amounts are in kronor with at most two decimals (ore), as on the Stripe payout report. */
public record CreateStripePayoutRequest(
    LocalDate payoutDate,
    @JsonDeserialize(using = StrictAmountDeserializer.class) BigDecimal grossAmount,
    @JsonDeserialize(using = StrictAmountDeserializer.class) BigDecimal feeAmount,
    String reference
) {
  public CreateStripePayoutRequest(LocalDate payoutDate, int grossAmount, int feeAmount, String reference) {
    this(payoutDate, BigDecimal.valueOf(grossAmount), BigDecimal.valueOf(feeAmount), reference);
  }
}
