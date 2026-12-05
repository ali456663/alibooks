package se.cloudshop.supplier;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** A dated, immutable-in-practice payment row for a supplier invoice. */
@Entity
@Table(name = "supplier_invoice_payments")
public class SupplierPayment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne
  @JoinColumn(name = "supplier_invoice_id", nullable = false)
  @JsonIgnore
  private SupplierInvoice invoice;

  @Column(name = "payment_date", nullable = false)
  private LocalDate paymentDate;

  @Column(precision = 19, scale = 2)
  private BigDecimal amount = BigDecimal.ZERO.setScale(2);

  @Column(name = "amount_minor")
  private Long amountMinor;

  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";

  private String reference;
  private Instant createdAt;

  protected SupplierPayment() {
  }

  SupplierPayment(SupplierInvoice invoice, LocalDate paymentDate, int amount, String reference) {
    this(invoice, paymentDate, toMinorUnits(amount), reference, true);
  }

  private SupplierPayment(SupplierInvoice invoice, LocalDate paymentDate, long amountMinor, String reference, boolean minorUnits) {
    this.invoice = invoice;
    this.paymentDate = paymentDate;
    this.amountMinor = amountMinor;
    this.amount = BigDecimal.valueOf(amountMinor, 2);
    this.currencyCode = invoice.getCurrencyCode();
    this.reference = reference == null ? "" : reference.trim();
    this.createdAt = Instant.now();
  }

  static SupplierPayment ofMinor(SupplierInvoice invoice, LocalDate paymentDate, long amountMinor, String reference) {
    return new SupplierPayment(invoice, paymentDate, amountMinor, reference, true);
  }

  public Long getId() {
    return id;
  }

  public LocalDate getPaymentDate() {
    return paymentDate;
  }

  public int getAmount() {
    return amount == null ? 0 : amount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  @com.fasterxml.jackson.annotation.JsonProperty("amountMinor")
  public long getAmountMinor() {
    validateMinorUnitShadow();
    return amountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public String getReference() {
    return reference;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  long getAmountMinorValue() {
    return getAmountMinor();
  }

  private static long toMinorUnits(int amount) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Supplier payment is outside the supported money range.", exception);
    }
  }

  @PostLoad
  @PrePersist
  @PreUpdate
  void validateMinorUnitShadow() {
    if (amount == null || amountMinor == null
        || amount.stripTrailingZeros().scale() > 2
        || amount.compareTo(BigDecimal.valueOf(amountMinor, 2)) != 0
        || !"SEK".equals(currencyCode)) {
      throw new IllegalStateException("Supplier payment minor units or currency do not match the payment amount.");
    }
  }
}
