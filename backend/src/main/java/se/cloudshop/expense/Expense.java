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
  // numeric(19,2) since step 4 of the ore migration; always equal to the ore shadow / 100.
  @jakarta.persistence.Column(name = "net_amount", precision = 19, scale = 2)
  private BigDecimal netAmount = BigDecimal.ZERO.setScale(2);
  @jakarta.persistence.Column(name = "vat_amount", precision = 19, scale = 2)
  private BigDecimal vatAmount = BigDecimal.ZERO.setScale(2);
  @jakarta.persistence.Column(name = "total_amount", precision = 19, scale = 2)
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

  /** Whole-krona amounts; kept for callers that have no ore (card purchases, tests). */
  public Expense(LocalDate expenseDate, String description, int netAmount, int vatAmount, String category, String paidFrom) {
    this(expenseDate, description, Math.multiplyExact((long) netAmount, 100L),
        Math.multiplyExact((long) vatAmount, 100L), category, paidFrom, true);
  }

  private Expense(LocalDate expenseDate, String description, long netMinor, long vatMinor, String category, String paidFrom,
      boolean exact) {
    long totalMinor;
    try {
      totalMinor = Math.addExact(netMinor, vatMinor);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Expense totalAmount is outside the supported money range.", exception);
    }
    this.expenseDate = expenseDate;
    this.description = description;
    this.netAmountMinor = netMinor;
    this.vatAmountMinor = vatMinor;
    this.totalAmountMinor = totalMinor;
    this.netAmount = BigDecimal.valueOf(netMinor, 2);
    this.vatAmount = BigDecimal.valueOf(vatMinor, 2);
    this.totalAmount = BigDecimal.valueOf(totalMinor, 2);
    this.category = category;
    this.paidFrom = paidFrom;
    this.createdAt = Instant.now();
  }

  /** Amounts in ore. The total is always net + VAT, exactly. */
  public static Expense ofMinor(LocalDate expenseDate, String description, long netMinor, long vatMinor, String category,
      String paidFrom) {
    return new Expense(expenseDate, description, netMinor, vatMinor, category, paidFrom, true);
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

  /** Net amount in kronor with two decimals, equal to {@link #getNetAmountMinor()} / 100. */
  public BigDecimal getNetAmount() {
    return netAmount;
  }

  public BigDecimal getVatAmount() {
    return vatAmount;
  }

  public BigDecimal getTotalAmount() {
    return totalAmount;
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
   * The kronor columns (numeric(19,2)) are authoritative and the ore shadows must
   * equal them * 100. Older rows without shadows get them from the kronor amount;
   * a contradiction is never repaired here (the database guard and the money
   * verifier block it).
   */
  @PostLoad
  void synchronizeMinorUnitShadowsFromLegacy() {
    if (netAmountMinor == null) netAmountMinor = toMinorUnits(netAmount, "netAmount");
    if (vatAmountMinor == null) vatAmountMinor = toMinorUnits(vatAmount, "vatAmount");
    if (totalAmountMinor == null) totalAmountMinor = toMinorUnits(totalAmount, "totalAmount");
  }

  @PrePersist
  @PreUpdate
  void synchronizeMinorUnits() {
    netAmountMinor = toMinorUnits(netAmount, "netAmount");
    vatAmountMinor = toMinorUnits(vatAmount, "vatAmount");
    totalAmountMinor = toMinorUnits(totalAmount, "totalAmount");
  }

  // Exact: more than two decimals or a value outside the long range is refused, never rounded.
  private static long toMinorUnits(BigDecimal amount, String field) {
    if (amount == null) {
      throw new IllegalArgumentException("Expense " + field + " is required.");
    }
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Expense " + field + " must be a whole number of ore within the supported range.", exception);
    }
  }

  private static long minorValue(Long shadow, BigDecimal legacyAmount, String field) {
    return shadow == null ? toMinorUnits(legacyAmount, field) : shadow;
  }
}
