package se.cloudshop.accounting;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "stripe_payouts")
public class StripePayout {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private LocalDate payoutDate;
  @Column(precision = 19, scale = 2)
  private BigDecimal grossAmount;
  @Column(precision = 19, scale = 2)
  private BigDecimal feeAmount;
  @Column(precision = 19, scale = 2)
  private BigDecimal netAmount;
  @Column(name = "gross_amount_minor")
  private Long grossAmountMinor;
  @Column(name = "fee_amount_minor")
  private Long feeAmountMinor;
  @Column(name = "net_amount_minor")
  private Long netAmountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String reference;
  private String voucherNumber;
  private Instant createdAt;

  public StripePayout() {
  }

  /** Exact ore; there is deliberately no whole-krona constructor. */
  public static StripePayout ofMinor(LocalDate payoutDate, long grossMinor, long feeMinor, String reference,
      String voucherNumber) {
    return new StripePayout(payoutDate, grossMinor, feeMinor, reference, voucherNumber);
  }

  private StripePayout(LocalDate payoutDate, long grossMinor, long feeMinor, String reference, String voucherNumber) {
    this.payoutDate = payoutDate;
    this.grossAmountMinor = grossMinor;
    this.feeAmountMinor = feeMinor;
    this.netAmountMinor = Math.subtractExact(grossMinor, feeMinor);
    this.grossAmount = BigDecimal.valueOf(grossMinor, 2);
    this.feeAmount = BigDecimal.valueOf(feeMinor, 2);
    this.netAmount = BigDecimal.valueOf(this.netAmountMinor, 2);
    this.reference = reference;
    this.voucherNumber = voucherNumber;
    this.createdAt = Instant.now();
  }

  @PostLoad
  private void validateMinorUnitShadow() {
    grossAmountMinor = checked(grossAmountMinor, grossAmount, "gross amount");
    feeAmountMinor = checked(feeAmountMinor, feeAmount, "fee");
    netAmountMinor = checked(netAmountMinor, netAmount, "net amount");
  }

  @PrePersist
  @PreUpdate
  private void synchronizeMinorUnits() {
    grossAmountMinor = checked(grossAmountMinor, grossAmount, "gross amount");
    feeAmountMinor = checked(feeAmountMinor, feeAmount, "fee");
    netAmountMinor = checked(netAmountMinor, netAmount, "net amount");
  }

  /** A shadow that disagrees with the kronor amount is refused, never repaired. */
  private static Long checked(Long minor, BigDecimal kronor, String field) {
    if (kronor == null) {
      return minor;
    }
    long exact;
    try {
      exact = kronor.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalStateException("Stripe payout " + field + " is not a whole number of ore.", exception);
    }
    if (minor != null && minor != exact) {
      throw new IllegalStateException("Stripe payout " + field + " shadow does not match the ledger amount.");
    }
    return exact;
  }

  public Long getId() {
    return id;
  }

  public LocalDate getPayoutDate() {
    return payoutDate;
  }

  public BigDecimal getGrossAmount() {
    return grossAmount;
  }

  public BigDecimal getFeeAmount() {
    return feeAmount;
  }

  public BigDecimal getNetAmount() {
    return netAmount;
  }

  public Long getGrossAmountMinor() {
    return grossAmountMinor;
  }

  public Long getFeeAmountMinor() {
    return feeAmountMinor;
  }

  public Long getNetAmountMinor() {
    return netAmountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public String getReference() {
    return reference;
  }

  public String getVoucherNumber() {
    return voucherNumber;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
