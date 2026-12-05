package se.cloudshop.card;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import jakarta.persistence.PostLoad;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "card_purchases")
public class CardPurchase {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private LocalDate purchaseDate;
  private String merchantName;
  private String cardHolder;
  private String cardLast4;
  private String reference;
  @Column(name = "net_amount", precision = 19, scale = 2)
  private BigDecimal netAmount;
  @Column(name = "vat_amount", precision = 19, scale = 2)
  private BigDecimal vatAmount;
  @Column(name = "total_amount", precision = 19, scale = 2)
  private BigDecimal totalAmount;
  @Column(name = "net_amount_minor")
  private Long netAmountMinor;
  @Column(name = "vat_amount_minor")
  private Long vatAmountMinor;
  @Column(name = "total_amount_minor")
  private Long totalAmountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String category;
  private String clearingAccount;
  private String status;
  private Long bookedExpenseId;
  private Instant createdAt;
  private Instant updatedAt;

  public CardPurchase() {
  }

  public CardPurchase(
      LocalDate purchaseDate,
      String merchantName,
      String cardHolder,
      String cardLast4,
      String reference,
      int totalAmount,
      int vatAmount,
      String category,
      String clearingAccount
  ) {
    this(purchaseDate, merchantName, cardHolder, cardLast4, reference, toMinorUnits(totalAmount), toMinorUnits(vatAmount),
        category, clearingAccount);
  }

  /** Card purchase in exact ore; net is total minus VAT and never negative. */
  public CardPurchase(
      LocalDate purchaseDate,
      String merchantName,
      String cardHolder,
      String cardLast4,
      String reference,
      long totalMinor,
      long vatMinor,
      String category,
      String clearingAccount
  ) {
    if (totalMinor <= 0 || vatMinor < 0 || vatMinor > totalMinor) {
      throw new IllegalArgumentException("Card purchase needs a positive total and VAT between zero and the total.");
    }
    this.purchaseDate = purchaseDate;
    this.merchantName = merchantName;
    this.cardHolder = cardHolder;
    this.cardLast4 = cardLast4;
    this.reference = reference;
    this.totalAmountMinor = totalMinor;
    this.vatAmountMinor = vatMinor;
    this.netAmountMinor = totalMinor - vatMinor;
    this.totalAmount = BigDecimal.valueOf(totalMinor, 2);
    this.vatAmount = BigDecimal.valueOf(vatMinor, 2);
    this.netAmount = BigDecimal.valueOf(this.netAmountMinor, 2);
    this.category = category;
    this.clearingAccount = clearingAccount;
    this.status = "review";
    this.createdAt = Instant.now();
    this.updatedAt = this.createdAt;
  }

  public Long getId() {
    return id;
  }

  public LocalDate getPurchaseDate() {
    return purchaseDate;
  }

  public String getMerchantName() {
    return merchantName;
  }

  public String getCardHolder() {
    return cardHolder;
  }

  public String getCardLast4() {
    return cardLast4;
  }

  public String getReference() {
    return reference;
  }

  public BigDecimal getNetAmount() {
    return netAmount;
  }

  public BigDecimal getVatAmount() {
    return vatAmount;
  }

  public BigDecimal getTotalAmount() {
    return totalAmount;
  }

  /** Exact ore; stops with 409 when the stored kronor and ore disagree. */
  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getNetAmountMinorValue() {
    return minorValue(netAmountMinor, netAmount);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getVatAmountMinorValue() {
    return minorValue(vatAmountMinor, vatAmount);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getTotalAmountMinorValue() {
    return minorValue(totalAmountMinor, totalAmount);
  }

  private static long minorValue(Long minor, BigDecimal amount) {
    if (minor == null) {
      return toMinorUnits(amount);
    }
    if (amount != null && toMinorUnits(amount) != minor) {
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
          "Card purchase has contradicting kronor and ore values. Run the money verifier before continuing.");
    }
    return minor;
  }

  @PostLoad
  void synchronizeMinorUnitShadowFromLegacy() {
    if (netAmountMinor == null && netAmount != null) netAmountMinor = toMinorUnits(netAmount);
    if (vatAmountMinor == null && vatAmount != null) vatAmountMinor = toMinorUnits(vatAmount);
    if (totalAmountMinor == null && totalAmount != null) totalAmountMinor = toMinorUnits(totalAmount);
  }

  public Long getNetAmountMinor() {
    return netAmountMinor;
  }

  public Long getVatAmountMinor() {
    return vatAmountMinor;
  }

  public Long getTotalAmountMinor() {
    return totalAmountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public String getCategory() {
    return category;
  }

  public String getClearingAccount() {
    return clearingAccount;
  }

  public String getStatus() {
    return status;
  }

  public Long getBookedExpenseId() {
    return bookedExpenseId;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void markBooked(Long bookedExpenseId) {
    this.status = "booked";
    this.bookedExpenseId = bookedExpenseId;
    this.updatedAt = Instant.now();
  }

  private static long toMinorUnits(int amount) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Card purchase amount is outside the supported minor-unit range.", exception);
    }
  }

  /** Exact: a value with more than two decimals is refused, never rounded. */
  static long toMinorUnits(BigDecimal amount) {
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Card purchase amount must be a whole number of ore.", exception);
    }
  }
}
