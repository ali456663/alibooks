package se.cloudshop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import se.cloudshop.product.Product;

class OrderTest {

  @Test
  void rejectsStoredInvoiceWhenAnyMoneyShadowIsMissingOrContradictory() {
    for (String field : new String[] {"netAmountMinor", "vatAmountMinor", "totalAmountMinor",
        "paidAmountMinor", "refundedAmountMinor", "ordinaryPriceMinor", "discountAmountMinor"}) {
      Order missing = new Order("Test", new Product("PT", "Training", 1000), Instant.now());
      ReflectionTestUtils.setField(missing, field, null);
      assertThatThrownBy(missing::validateMinorUnitShadow)
          .as("missing " + field).isInstanceOf(OrderMoneyIntegrityException.class);

      Order contradictory = new Order("Test", new Product("PT", "Training", 1000), Instant.now());
      long original = (long) ReflectionTestUtils.getField(contradictory, field);
      ReflectionTestUtils.setField(contradictory, field, original + 1);
      assertThatThrownBy(contradictory::validateMinorUnitsBeforeUpdate)
          .as("contradictory " + field).isInstanceOf(OrderMoneyIntegrityException.class);
      assertThat(ReflectionTestUtils.getField(contradictory, field)).isEqualTo(original + 1);
    }
  }

  @Test
  void initializesOnlyAbsentShadowsOnNewInvoiceAndRejectsContradictions() {
    Order fresh = new Order("Test", new Product("PT", "Training", 1000), Instant.now());
    ReflectionTestUtils.setField(fresh, "netAmountMinor", null);
    fresh.initializeMinorUnits();
    assertThat(fresh.getNetAmountMinor()).isEqualTo(100_000L);

    ReflectionTestUtils.setField(fresh, "vatAmountMinor", 25_001L);
    assertThatThrownBy(fresh::initializeMinorUnits)
        .isInstanceOf(OrderMoneyIntegrityException.class);
    assertThat(fresh.getVatAmountMinor()).isEqualTo(25_001L);
  }

  @Test
  void rejectsStoredInvoiceWithUnexpectedCurrency() {
    Order order = new Order("Test", new Product("PT", "Training", 1000), Instant.now());
    ReflectionTestUtils.setField(order, "currencyCode", "EUR");
    assertThatThrownBy(order::validateMinorUnitShadow)
        .isInstanceOf(OrderMoneyIntegrityException.class);
  }

  @Test
  void largePriceVatDoesNotLoseAWholeKronaToFloatPrecision() {
    Order order = new Order("Test", new Product("Test", "Test", 100_000_004), Instant.now());
    assertThat(order.getVatAmount()).isEqualByComparingTo("25000001");
    assertThat(order.getTotalAmount()).isEqualByComparingTo("125000005");
  }

  @Test
  void invoiceVatWithOreIsRoundedOnceToWholeOreHalfUp() {
    Order order = new Order("Test", new Product("Test", "Test", 1), Instant.now());
    assertThat(order.vatAmountMinorValue()).isEqualTo(25L);
    assertThat(order.getTotalAmount()).isEqualByComparingTo("1.25");

    Product oreProduct = new Product("Test", "Test", 1);
    oreProduct.setPrice(new java.math.BigDecimal("49.30"));
    Order rounded = new Order("Test", oreProduct, Instant.now(), 3);
    // 3 x 49.30 = 147.90 net; 25 % = 36.975 -> 36.98 (half up, once per invoice).
    assertThat(rounded.netAmountMinorValue()).isEqualTo(14_790L);
    assertThat(rounded.vatAmountMinorValue()).isEqualTo(3_698L);
    assertThat(rounded.totalAmountMinorValue()).isEqualTo(18_488L);
  }

  @Test
  void rejectsOverflowInQuantityAndTotal() {
    assertThatThrownBy(() -> new Order("Test", new Product("Test", "Test", 1_000_000_000), Instant.now(), 3))
        .isInstanceOf(ArithmeticException.class);
    assertThatThrownBy(() -> new Order("Test", new Product("Test", "Test", 2_000_000_000), Instant.now()))
        .isInstanceOf(ArithmeticException.class);
  }

  @Test
  void calculatesInvoiceAmountsFromProductPriceAndQuantity() {
    Order order = new Order("Ali Wafa", new Product("PT", "Training", 1000), Instant.now(), 2);

    assertThat(order.getNetAmount()).isEqualByComparingTo("2000");
    assertThat(order.getVatAmount()).isEqualByComparingTo("500");
    assertThat(order.getTotalAmount()).isEqualByComparingTo("2500");
    assertThat(order.getOrdinaryPriceMinor()).isEqualTo(200_000L);
    assertThat(order.getNetAmountMinor()).isEqualTo(200_000L);
    assertThat(order.getVatAmountMinor()).isEqualTo(50_000L);
    assertThat(order.getTotalAmountMinor()).isEqualTo(250_000L);
    assertThat(order.getCurrencyCode()).isEqualTo("SEK");
  }

  @Test
  void exposesExactInvoiceMinorUnitContractAlongsideLegacyFields() throws Exception {
    Order order = new Order("Ali Wafa", new Product("PT", "Training", 1000), Instant.now(), 2);

    var json = new ObjectMapper().findAndRegisterModules().valueToTree(order);

    assertThat(json.path("totalAmount").asInt()).isEqualTo(2500);
    assertThat(json.path("totalAmountMinor").asLong()).isEqualTo(250_000L);
    assertThat(json.path("currencyCode").asText()).isEqualTo("SEK");
  }

  @Test
  void keepsPaymentAndRefundShadowAmountsInMinorUnits() {
    Order order = new Order("Ali Wafa", new Product("PT", "Training", 1000), Instant.now());

    order.registerPaymentMinor(java.time.LocalDate.of(2026, 9, 20), 50000L, "bank-1");
    order.registerRefundMinor(java.time.LocalDate.of(2026, 9, 21), 10000L, "refund-1");

    assertThat(order.getPaidAmountMinor()).isEqualTo(50_000L);
    assertThat(order.getRefundedAmountMinor()).isEqualTo(10_000L);
    assertThat(order.getPayments()).singleElement().extracting(se.cloudshop.order.InvoicePayment::getAmountMinor)
        .isEqualTo(50_000L);
  }

  @Test
  void usesMinorUnitsForRemainingAndRefundableAmounts() {
    Order order = new Order("Ali Wafa", new Product("PT", "Training", 1000), Instant.now());

    order.registerPaymentMinor(java.time.LocalDate.of(2026, 9, 20), 50000L, "bank-1");
    assertThat(order.getRemainingAmountMinor()).isEqualTo(75_000L);
    assertThat(order.getRemainingAmount()).isEqualByComparingTo("750");

    order.setStatus("CREDITED");
    order.registerRefundMinor(java.time.LocalDate.of(2026, 9, 21), 10000L, "refund-1");
    assertThat(order.getRefundableAmount()).isEqualByComparingTo("400");
  }

  @Test
  void rejectsPaymentAndRefundBeyondTheInvoice() {
    Order order = new Order("Ali Wafa", new Product("PT", "Training", 1000), Instant.now());

    assertThatThrownBy(() -> order.registerPaymentMinor(java.time.LocalDate.of(2026, 9, 20), 125100L, "bank-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("greater than the remaining");
    order.registerPaymentMinor(java.time.LocalDate.of(2026, 9, 20), 125000L, "bank-1");
    order.setStatus("CREDITED");
    assertThatThrownBy(() -> order.registerRefundMinor(java.time.LocalDate.of(2026, 9, 21), 125100L, "refund-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("greater than the refundable");
  }

  @Test
  void acceptsConsistentCreditInvoiceAmounts() {
    Order order = new Order("Ali Wafa", new Product("PT", "Training", 1000), Instant.now());

    order.setAmounts(-1000, -250, -1250);

    assertThat(order.getNetAmount()).isEqualByComparingTo("-1000");
    assertThat(order.getVatAmount()).isEqualByComparingTo("-250");
    assertThat(order.getTotalAmount()).isEqualByComparingTo("-1250");
  }

  @Test
  void rejectsInvoiceAmountsWhenTotalDoesNotMatchNetPlusVat() {
    Order order = new Order("Ali Wafa", new Product("PT", "Training", 1000), Instant.now());

    assertThatThrownBy(() -> order.setAmounts(1000, 250, 1200))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("total must equal net amount plus VAT");
  }

  @Test
  void rejectsInvoiceAmountsThatMixPositiveAndNegativeValues() {
    Order order = new Order("Ali Wafa", new Product("PT", "Training", 1000), Instant.now());

    assertThatThrownBy(() -> order.setAmounts(1000, -250, 750))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("must not mix positive and negative");
  }
}
