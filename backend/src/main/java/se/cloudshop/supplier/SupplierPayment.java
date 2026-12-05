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

  // numeric(19,2) since step 4 of the ore migration.
  @Column(name = "amount", precision = 19, scale = 2)
  private BigDecimal amount;

  @Column(name = "amount_minor")
  private Long amountMinor;

  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";

  private String reference;
  private Instant createdAt;

  protected SupplierPayment() {
  }

  SupplierPayment(SupplierInvoice invoice, LocalDate paymentDate, long amountMinor, String reference) {
    this.invoice = invoice;
    this.paymentDate = paymentDate;
    this.amount = BigDecimal.valueOf(amountMinor, 2);
    this.amountMinor = amountMinor;
    this.currencyCode = invoice.getCurrencyCode();
    this.reference = reference == null ? "" : reference.trim();
    this.createdAt = Instant.now();
  }

  public Long getId() {
    return id;
  }

  public LocalDate getPaymentDate() {
    return paymentDate;
  }

  public BigDecimal getAmount() {
    return amount;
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

  private static long toMinorUnits(BigDecimal amount) {
    if (amount == null) {
      throw new IllegalStateException("Supplier payment amount is required.");
    }
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalStateException("Supplier payment amount must be a whole number of ore.", exception);
    }
  }

  @PostLoad
  @PrePersist
  @PreUpdate
  void validateMinorUnitShadow() {
    if (amountMinor == null || amountMinor.longValue() != toMinorUnits(amount) || !"SEK".equals(currencyCode)) {
      throw new IllegalStateException("Supplier payment minor units or currency do not match the payment amount.");
    }
  }
}
