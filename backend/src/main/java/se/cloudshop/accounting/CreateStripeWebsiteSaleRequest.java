package se.cloudshop.accounting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.math.BigDecimal;
import java.time.LocalDate;
import se.cloudshop.order.StrictAmountDeserializer;

/** totalAmount is in kronor including VAT, with at most two decimals (ore). */
public record CreateStripeWebsiteSaleRequest(
    LocalDate saleDate,
    @JsonDeserialize(using = StrictAmountDeserializer.class) BigDecimal totalAmount,
    String reference,
    Integer vatPercent
) {
  public CreateStripeWebsiteSaleRequest(LocalDate saleDate, int totalAmount, String reference, Integer vatPercent) {
    this(saleDate, BigDecimal.valueOf(totalAmount), reference, vatPercent);
  }

  public CreateStripeWebsiteSaleRequest(LocalDate saleDate, int totalAmount, String reference) {
    this(saleDate, totalAmount, reference, 25);
  }

  public int effectiveVatPercent() {
    return vatPercent == null ? 25 : vatPercent;
  }
}
