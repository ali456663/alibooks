package se.cloudshop.expense;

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
@Table(name = "expenses")
public class Expense {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private LocalDate expenseDate;
  private String description;
  @jakarta.persistence.Column(name = "net_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal netAmount = BigDecimal.ZERO.setScale(2);
  @jakarta.persistence.Column(name = "vat_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal vatAmount = BigDecimal.ZERO.setScale(2);
  @jakarta.persistence.Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);
  @jakarta.persistence.Column(name = "net_amount_minor")
  private Long netAmountMinor;
  @jakarta.persistence.Column(name = "vat_amount_minor")
  private Long vatAmountMinor;
  @jakarta.persistence.Column(name = "total_amount_minor")
  private Long totalAmountMinor;
  @jakarta.persistence.Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String category;
  private String paidFrom;
  private String receiptFileName;
  private String receiptContentType;
  private String receiptStoragePath;
  private String receiptSha256;
  private Instant receiptUploadedAt;
  private Instant createdAt;

  public Expense() {
  }

  public Expense(LocalDate expenseDate, String description, int netAmount, int vatAmount, String category, String paidFrom) {
    this(expenseDate, description, toMinorUnits(netAmount, "netAmount"), toMinorUnits(vatAmount, "vatAmount"), category, paidFrom, true);
  }

  private Expense(LocalDate expenseDate, String description, long netAmountMinor, long vatAmountMinor, String category, String paidFrom, boolean minorUnits) {
    long totalMinor = Math.addExact(netAmountMinor, vatAmountMinor);
    this.expenseDate = expenseDate;
    this.description = description;
    this.netAmount = BigDecimal.valueOf(netAmountMinor, 2);
    this.vatAmount = BigDecimal.valueOf(vatAmountMinor, 2);
    this.totalAmount = BigDecimal.valueOf(totalMinor, 2);
    this.netAmountMinor = netAmountMinor;
    this.vatAmountMinor = vatAmountMinor;
    this.totalAmountMinor = totalMinor;
    this.category = category;
    this.paidFrom = paidFrom;
    this.createdAt = Instant.now();
  }

  public static Expense ofMinor(LocalDate expenseDate, String description, long netAmountMinor, long vatAmountMinor, String category, String paidFrom) {
    return new Expense(expenseDate, description, netAmountMinor, vatAmountMinor, category, paidFrom, true);
  }

  public Long getId() {
    return id;
  }

  public LocalDate getExpenseDate() {
    return expenseDate;
  }

  public String getDescription() {
    return description;
  }

  public int getNetAmount() {
    return netAmount == null ? 0 : netAmount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public int getVatAmount() {
    return vatAmount == null ? 0 : vatAmount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public int getTotalAmount() {
    return totalAmount == null ? 0 : totalAmount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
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

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getNetAmountMinorValue() {
    return minorValue(netAmountMinor, netAmount, "netAmount");
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getVatAmountMinorValue() {
    return minorValue(vatAmountMinor, vatAmount, "vatAmount");
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getTotalAmountMinorValue() {
    return minorValue(totalAmountMinor, totalAmount, "totalAmount");
  }

  public String getCategory() {
    return category;
  }

  public String getPaidFrom() {
    return paidFrom;
  }

  public String getReceiptFileName() {
    return receiptFileName;
  }

  public String getReceiptContentType() {
    return receiptContentType;
  }

  public String getReceiptStoragePath() {
    return receiptStoragePath;
  }

  public String getReceiptSha256() {
    return receiptSha256;
  }

  public Instant getReceiptUploadedAt() {
    return receiptUploadedAt;
  }

  public boolean hasReceipt() {
    return receiptStoragePath != null && !receiptStoragePath.isBlank();
  }

  public boolean getHasReceipt() {
    return hasReceipt();
  }

  public void setReceipt(String receiptFileName, String receiptContentType, String receiptStoragePath) {
    setReceipt(receiptFileName, receiptContentType, receiptStoragePath, "", Instant.now());
  }

  public void setReceipt(String receiptFileName, String receiptContentType, String receiptStoragePath, String receiptSha256, Instant receiptUploadedAt) {
    this.receiptFileName = receiptFileName;
    this.receiptContentType = receiptContentType;
    this.receiptStoragePath = receiptStoragePath;
    this.receiptSha256 = receiptSha256;
    this.receiptUploadedAt = receiptUploadedAt == null ? Instant.now() : receiptUploadedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  /**
   * The whole-krona columns remain authoritative while the minor-unit migration is staged.
   * This keeps older rows and direct legacy imports compatible without losing the new shadow data.
   */
  @PostLoad
  void synchronizeMinorUnitShadowsFromLegacy() {
    synchronizeMinorUnits();
  }

  @PrePersist
  @PreUpdate
  void synchronizeMinorUnits() {
    netAmountMinor = toMinorUnits(netAmount, "netAmount");
    vatAmountMinor = toMinorUnits(vatAmount, "vatAmount");
    totalAmountMinor = toMinorUnits(totalAmount, "totalAmount");
  }

  private static long toMinorUnits(BigDecimal amount, String field) {
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Expense " + field + " is outside the supported money range.", exception);
    }
  }

  private static long toMinorUnits(int amount, String field) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Expense " + field + " is outside the supported money range.", exception);
    }
  }

  private static long minorValue(Long shadow, BigDecimal legacyAmount, String field) {
    return shadow == null ? toMinorUnits(legacyAmount, field) : shadow;
  }
}
