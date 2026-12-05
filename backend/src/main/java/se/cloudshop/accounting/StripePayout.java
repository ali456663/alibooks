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
  private BigDecimal grossAmount = BigDecimal.ZERO.setScale(2);
  @Column(precision = 19, scale = 2)
  private BigDecimal feeAmount = BigDecimal.ZERO.setScale(2);
  @Column(precision = 19, scale = 2)
  private BigDecimal netAmount = BigDecimal.ZERO.setScale(2);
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

  public StripePayout(LocalDate payoutDate, int grossAmount, int feeAmount, String reference, String voucherNumber) {
    this(payoutDate, toMinorUnits(grossAmount), toMinorUnits(feeAmount), reference, voucherNumber, true);
  }

  private StripePayout(LocalDate payoutDate, long grossAmountMinor, long feeAmountMinor, String reference, String voucherNumber, boolean minorUnits) {
    long computedNetMinor = Math.subtractExact(grossAmountMinor, feeAmountMinor);
    this.payoutDate = payoutDate;
    this.grossAmountMinor = grossAmountMinor;
    this.feeAmountMinor = feeAmountMinor;
    this.netAmountMinor = computedNetMinor;
    this.grossAmount = BigDecimal.valueOf(grossAmountMinor, 2);
    this.feeAmount = BigDecimal.valueOf(feeAmountMinor, 2);
    this.netAmount = BigDecimal.valueOf(computedNetMinor, 2);
    this.reference = reference;
    this.voucherNumber = voucherNumber;
    this.createdAt = Instant.now();
  }

  public static StripePayout ofMinor(LocalDate payoutDate, long grossAmountMinor, long feeAmountMinor, String reference, String voucherNumber) {
    return new StripePayout(payoutDate, grossAmountMinor, feeAmountMinor, reference, voucherNumber, true);
  }

  @PostLoad
  private void validateMinorUnitShadow() {
    if (grossAmountMinor != null && !matchesMinor(grossAmount, grossAmountMinor)) {
      throw new IllegalStateException("Stripe payout gross amount shadow does not match the ledger amount.");
    }
    if (feeAmountMinor != null && !matchesMinor(feeAmount, feeAmountMinor)) {
      throw new IllegalStateException("Stripe payout fee shadow does not match the ledger amount.");
    }
    if (netAmountMinor != null && !matchesMinor(netAmount, netAmountMinor)) {
      throw new IllegalStateException("Stripe payout net amount shadow does not match the ledger amount.");
    }
    synchronizeMinorUnits();
  }

  @PrePersist
  @PreUpdate
  private void synchronizeMinorUnits() {
    if (grossAmountMinor == null) grossAmountMinor = toMinorUnits(grossAmount);
    if (feeAmountMinor == null) feeAmountMinor = toMinorUnits(feeAmount);
    if (netAmountMinor == null) netAmountMinor = toMinorUnits(netAmount);
    grossAmount = BigDecimal.valueOf(grossAmountMinor, 2);
    feeAmount = BigDecimal.valueOf(feeAmountMinor, 2);
    netAmount = BigDecimal.valueOf(netAmountMinor, 2);
  }

  public Long getId() {
    return id;
  }

  public LocalDate getPayoutDate() {
    return payoutDate;
  }

  public int getGrossAmount() {
    return wholeKronaTruncated(grossAmount);
  }

  public int getFeeAmount() {
    return wholeKronaTruncated(feeAmount);
  }

  public int getNetAmount() {
    return wholeKronaTruncated(netAmount);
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

  private static boolean matchesMinor(BigDecimal amount, long minor) {
    return amount != null && amount.stripTrailingZeros().scale() <= 2 && amount.compareTo(BigDecimal.valueOf(minor, 2)) == 0;
  }

  private static long toMinorUnits(BigDecimal amount) {
    return amount == null ? 0L : amount.movePointRight(2).longValueExact();
  }

  private static int wholeKronaTruncated(BigDecimal amount) {
    return amount == null ? 0 : amount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  private static long toMinorUnits(int amount) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Stripe payout amount is outside the supported minor-unit range.", exception);
    }
  }
}
