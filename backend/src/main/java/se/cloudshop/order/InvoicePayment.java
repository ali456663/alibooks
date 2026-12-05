package se.cloudshop.order;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "invoice_payments")
public class InvoicePayment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne
  @JsonIgnore
  private Order invoice;

  private LocalDate paymentDate;
  @Column(name = "amount", precision = 19, scale = 2)
  private BigDecimal amount;
  @Column(name = "amount_minor")
  private Long amountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String reference;
  private Instant createdAt;

  public InvoicePayment() {
  }

  static InvoicePayment ofMinor(Order invoice, LocalDate paymentDate, long amountMinor, String reference) {
    return new InvoicePayment(invoice, paymentDate, amountMinor, reference, true);
  }

  private InvoicePayment(Order invoice, LocalDate paymentDate, long amountMinor, String reference, boolean minor) {
    this.invoice = invoice;
    this.paymentDate = paymentDate;
    this.amountMinor = amountMinor;
    this.amount = BigDecimal.valueOf(amountMinor, 2);
    this.reference = reference;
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

  long getAmountMinorValue() {
    validateMinorUnitShadow();
    return amountMinor;
  }

  public Long getAmountMinor() {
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

  private static long toMinorUnits(BigDecimal amount) {
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      return Long.MIN_VALUE;
    }
  }

  @PostLoad
  @PrePersist
  @PreUpdate
  void validateMinorUnitShadow() {
    if (amountMinor == null || amount == null || amountMinor.longValue() != toMinorUnits(amount) || !"SEK".equals(currencyCode)) {
      throw new IllegalStateException("Invoice payment minor units or currency do not match the payment amount.");
    }
  }
}
