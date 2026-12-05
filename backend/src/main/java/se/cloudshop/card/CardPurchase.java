package se.cloudshop.card;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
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
  @Column(precision = 19, scale = 2)
  private BigDecimal netAmount = BigDecimal.ZERO.setScale(2);
  @Column(precision = 19, scale = 2)
  private BigDecimal vatAmount = BigDecimal.ZERO.setScale(2);
  @Column(precision = 19, scale = 2)
  private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);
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
    this(
        purchaseDate,
        merchantName,
        cardHolder,
        cardLast4,
        reference,
        toMinorUnits(totalAmount),
        toMinorUnits(vatAmount),
        category,
        clearingAccount,
        true
    );
  }

  private CardPurchase(
      LocalDate purchaseDate,
      String merchantName,
      String cardHolder,
      String cardLast4,
      String reference,
      long totalAmountMinor,
      long vatAmountMinor,
      String category,
      String clearingAccount,
      boolean minorUnits
  ) {
    long computedNetMinor = Math.max(Math.subtractExact(totalAmountMinor, vatAmountMinor), 0L);
    this.purchaseDate = purchaseDate;
    this.merchantName = merchantName;
    this.cardHolder = cardHolder;
    this.cardLast4 = cardLast4;
    this.reference = reference;
    this.totalAmountMinor = totalAmountMinor;
    this.vatAmountMinor = vatAmountMinor;
    this.netAmountMinor = computedNetMinor;
    this.totalAmount = BigDecimal.valueOf(totalAmountMinor, 2);
    this.vatAmount = BigDecimal.valueOf(vatAmountMinor, 2);
    this.netAmount = BigDecimal.valueOf(computedNetMinor, 2);
    this.category = category;
    this.clearingAccount = clearingAccount;
    this.status = "review";
    this.createdAt = Instant.now();
    this.updatedAt = this.createdAt;
  }

  public static CardPurchase ofMinor(
      LocalDate purchaseDate,
      String merchantName,
      String cardHolder,
      String cardLast4,
      String reference,
      long totalAmountMinor,
      long vatAmountMinor,
      String category,
      String clearingAccount
  ) {
    return new CardPurchase(
        purchaseDate,
        merchantName,
        cardHolder,
        cardLast4,
        reference,
        totalAmountMinor,
        vatAmountMinor,
        category,
        clearingAccount,
        true
    );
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

  public int getNetAmount() {
    return wholeKronaTruncated(netAmount);
  }

  public int getVatAmount() {
    return wholeKronaTruncated(vatAmount);
  }

  public int getTotalAmount() {
    return wholeKronaTruncated(totalAmount);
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

  private static int wholeKronaTruncated(BigDecimal amount) {
    return amount == null ? 0 : amount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  private static long toMinorUnits(int amount) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Card purchase amount is outside the supported minor-unit range.", exception);
    }
  }
}
