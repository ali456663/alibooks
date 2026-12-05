package se.cloudshop.accounting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.PostLoad;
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
  private BigDecimal amount;
  @Column(name = "amount_minor")
  private Long amountMinor;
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

  /** amountMinor is exact ore; there is deliberately no whole-krona constructor. */
  public static OwnerTransaction ofMinor(
      String type,
      LocalDate date,
      long amountMinor,
      String description,
      String reference,
      String debitAccount,
      String creditAccount
  ) {
    return new OwnerTransaction(type, date, amountMinor, description, reference, debitAccount, creditAccount);
  }

  private OwnerTransaction(
      String type,
      LocalDate date,
      long amountMinor,
      String description,
      String reference,
      String debitAccount,
      String creditAccount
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

  public Long getId() {
    return id;
  }

  public String getType() {
    return type;
  }

  public LocalDate getDate() {
    return date;
  }

  /** Kronor with ore, for the API. */
  public BigDecimal getAmount() {
    return amount;
  }

  public Long getAmountMinor() {
    return amountMinor;
  }

  /** Exact ore; a row whose kronor and ore disagree is refused, never guessed. */
  public long getAmountMinorValue() {
    if (amount == null && amountMinor == null) {
      throw new IllegalStateException("Owner transaction has no amount.");
    }
    if (amountMinor == null) {
      return toMinor(amount);
    }
    if (amount != null && toMinor(amount) != amountMinor) {
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
          "Owner transaction has contradicting kronor and ore values. Run the money verifier before continuing.");
    }
    return amountMinor;
  }

  @PostLoad
  void synchronizeMinorUnitShadowFromLegacy() {
    if (amountMinor == null && amount != null) amountMinor = toMinor(amount);
  }

  private static long toMinor(BigDecimal kronor) {
    try {
      return kronor.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
          "Owner transaction amount is not a whole number of ore.");
    }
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
