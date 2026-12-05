package se.cloudshop.accounting;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "owner_transactions")
public class OwnerTransaction {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "transaction_type")
  private String type;

  @Column(name = "transaction_date")
  private LocalDate date;

  @Column(precision = 19, scale = 2)
  private BigDecimal amount = BigDecimal.ZERO.setScale(2);
  @Column(name = "amount_minor")
  private Long amountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String description;
  private String reference;
  private String debitAccount;
  private String creditAccount;
  private String status;
  @Column(name = "voucher_number")
  private String voucherNumber;
  private Instant createdAt;
  private Instant updatedAt;

  public OwnerTransaction() {
  }

  public OwnerTransaction(
      String type,
      LocalDate date,
      int amount,
      String description,
      String reference,
      String debitAccount,
      String creditAccount
  ) {
    this(type, date, Math.multiplyExact((long) amount, 100L), description, reference, debitAccount, creditAccount, true);
  }

  private OwnerTransaction(
      String type,
      LocalDate date,
      long amountMinor,
      String description,
      String reference,
      String debitAccount,
      String creditAccount,
      boolean minorUnits
  ) {
    this.type = type;
    this.date = date;
    this.amountMinor = amountMinor;
    this.amount = BigDecimal.valueOf(amountMinor, 2);
    this.description = description;
    this.reference = reference;
    this.debitAccount = debitAccount;
    this.creditAccount = creditAccount;
    this.status = "draft";
    this.createdAt = Instant.now();
    this.updatedAt = this.createdAt;
  }

  public static OwnerTransaction ofMinor(
      String type,
      LocalDate date,
      long amountMinor,
      String description,
      String reference,
      String debitAccount,
      String creditAccount
  ) {
    return new OwnerTransaction(type, date, amountMinor, description, reference, debitAccount, creditAccount, true);
  }

  @PostLoad
  @PrePersist
  @PreUpdate
  private void synchronizeMinorUnits() {
    if (amountMinor == null) {
      amountMinor = amount == null ? 0L : amount.movePointRight(2).longValueExact();
    }
    amount = BigDecimal.valueOf(amountMinor, 2);
  }

  public Long getId() {
    return id;
  }

  public String getType() {
    return type;
  }

  public LocalDate getDate() {
    return date;
  }

  public int getAmount() {
    return amount == null ? 0 : amount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public Long getAmountMinor() {
    return amountMinor;
  }

  @JsonIgnore
  public long getAmountMinorValue() {
    return amountMinor == null ? (amount == null ? 0L : amount.movePointRight(2).longValueExact()) : amountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public String getDescription() {
    return description;
  }

  public String getReference() {
    return reference;
  }

  public String getDebitAccount() {
    return debitAccount;
  }

  public String getCreditAccount() {
    return creditAccount;
  }

  public String getStatus() {
    return status;
  }

  public String getVoucherNumber() {
    return voucherNumber;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void updateStatus(String status) {
    this.status = status;
    this.updatedAt = Instant.now();
  }

  public void markBooked(String voucherNumber) {
    this.status = "booked";
    this.voucherNumber = voucherNumber;
    this.updatedAt = Instant.now();
  }
}
