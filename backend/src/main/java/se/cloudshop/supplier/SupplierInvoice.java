package se.cloudshop.supplier;

import jakarta.persistence.Entity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "supplier_invoices")
public class SupplierInvoice {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne
  @JoinColumn(name = "supplier_id")
  private Supplier supplier;

  private String supplierName;
  private String supplierEmail;
  private String supplierOrgNumber;
  private LocalDate invoiceDate;
  private LocalDate dueDate;
  private String description;
  private String reference;
  @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "vat_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal vatAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "net_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal netAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "total_amount_minor")
  private Long totalAmountMinor;
  @Column(name = "vat_amount_minor")
  private Long vatAmountMinor;
  @Column(name = "net_amount_minor")
  private Long netAmountMinor;
  private String category;
  private String status;
  private LocalDate paidAt;
  @Column(name = "paid_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal paidAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "paid_amount_minor")
  private Long paidAmountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String paymentReference;
  private String paymentHistory;
  private LocalDate cancelledAt;
  private String cancellationVoucherNumber;
  @Column(columnDefinition = "boolean default false")
  private boolean selfBilling = false;
  private String buyerName;
  private String buyerReference;
  private String approvalReference;
  private Instant createdAt;

  @jakarta.persistence.OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
  @com.fasterxml.jackson.annotation.JsonIgnore
  private List<SupplierPayment> paymentRows = new ArrayList<>();

  public SupplierInvoice() {
  }

  public SupplierInvoice(
      Supplier supplier,
      LocalDate invoiceDate,
      LocalDate dueDate,
      String description,
      String reference,
      int totalAmount,
      int vatAmount,
      String category
  ) {
    this(
        supplier,
        invoiceDate,
        dueDate,
        description,
        reference,
        totalAmount,
        vatAmount,
        category,
        false,
        "",
        "",
        ""
    );
  }

  public SupplierInvoice(
      Supplier supplier,
      LocalDate invoiceDate,
      LocalDate dueDate,
      String description,
      String reference,
      int totalAmount,
      int vatAmount,
      String category,
      boolean selfBilling,
      String buyerName,
      String buyerReference,
      String approvalReference
  ) {
    this(supplier, invoiceDate, dueDate, description, reference,
        toMinorUnits(totalAmount, "totalAmount"), toMinorUnits(vatAmount, "vatAmount"),
        category, selfBilling, buyerName, buyerReference, approvalReference, true);
  }

  private SupplierInvoice(
      Supplier supplier,
      LocalDate invoiceDate,
      LocalDate dueDate,
      String description,
      String reference,
      long totalAmountMinor,
      long vatAmountMinor,
      String category,
      boolean selfBilling,
      String buyerName,
      String buyerReference,
      String approvalReference,
      boolean minorUnits
  ) {
    long netMinor = Math.max(0L, Math.subtractExact(totalAmountMinor, vatAmountMinor));
    this.supplier = supplier;
    this.supplierName = supplier.getName();
    this.supplierEmail = supplier.getEmail();
    this.supplierOrgNumber = supplier.getOrgNumber();
    this.invoiceDate = invoiceDate;
    this.dueDate = dueDate;
    this.description = description;
    this.reference = reference;
    this.totalAmount = BigDecimal.valueOf(totalAmountMinor, 2);
    this.vatAmount = BigDecimal.valueOf(vatAmountMinor, 2);
    this.netAmount = BigDecimal.valueOf(netMinor, 2);
    this.totalAmountMinor = totalAmountMinor;
    this.vatAmountMinor = vatAmountMinor;
    this.netAmountMinor = netMinor;
    this.category = category;
    this.status = "unpaid";
    this.paidAmount = BigDecimal.ZERO.setScale(2);
    this.paidAmountMinor = 0L;
    this.paymentReference = "";
    this.paymentHistory = "";
    this.selfBilling = selfBilling;
    this.buyerName = clean(buyerName);
    this.buyerReference = clean(buyerReference);
    this.approvalReference = clean(approvalReference);
    this.createdAt = Instant.now();
  }

  public static SupplierInvoice ofMinor(
      Supplier supplier,
      LocalDate invoiceDate,
      LocalDate dueDate,
      String description,
      String reference,
      long totalAmountMinor,
      long vatAmountMinor,
      String category,
      boolean selfBilling,
      String buyerName,
      String buyerReference,
      String approvalReference
  ) {
    return new SupplierInvoice(supplier, invoiceDate, dueDate, description, reference,
        totalAmountMinor, vatAmountMinor, category, selfBilling, buyerName, buyerReference, approvalReference, true);
  }

  public Long getId() {
    return id;
  }

  public Long getSupplierId() {
    return supplier == null ? null : supplier.getId();
  }

  public String getSupplierName() {
    return supplierName;
  }

  public String getSupplierEmail() {
    return supplierEmail;
  }

  public String getSupplierOrgNumber() {
    return supplierOrgNumber;
  }

  public LocalDate getInvoiceDate() {
    return invoiceDate;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public String getDescription() {
    return description;
  }

  public String getReference() {
    return reference;
  }

  public int getTotalAmount() {
    return totalAmount == null ? 0 : totalAmount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public int getVatAmount() {
    return vatAmount == null ? 0 : vatAmount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public int getNetAmount() {
    return netAmount == null ? 0 : netAmount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public Long getTotalAmountMinor() {
    return totalAmountMinor;
  }

  public Long getVatAmountMinor() {
    return vatAmountMinor;
  }

  public Long getNetAmountMinor() {
    return netAmountMinor;
  }

  public String getCategory() {
    return category;
  }

  public String getStatus() {
    return status;
  }

  public LocalDate getPaidAt() {
    return paidAt;
  }

  public int getPaidAmount() {
    return paidAmount == null ? 0 : paidAmount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public Long getPaidAmountMinor() {
    return paidAmountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public int getRemainingAmount() {
    return Math.toIntExact(getRemainingAmountMinor() / 100L);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getRemainingAmountMinor() {
    return Math.max(totalAmountMinorValue() - paidAmountMinorValue(), 0L);
  }

  public String getPaymentReference() {
    return paymentReference;
  }

  public String getPaymentHistory() {
    return paymentHistory;
  }

  public LocalDate getCancelledAt() {
    return cancelledAt;
  }

  public String getCancellationVoucherNumber() {
    return cancellationVoucherNumber;
  }

  public boolean isSelfBilling() {
    return selfBilling;
  }

  public String getBuyerName() {
    return buyerName;
  }

  public String getBuyerReference() {
    return buyerReference;
  }

  public String getApprovalReference() {
    return approvalReference;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void updateStatus(String status, LocalDate paidAt) {
    this.status = status;
    if ("paid".equals(status) && this.paidAt == null) {
      this.paidAt = paidAt == null ? LocalDate.now() : paidAt;
    }
  }

  public void markCancelled(LocalDate cancelledAt, String cancellationVoucherNumber) {
    this.status = "cancelled";
    this.cancelledAt = cancelledAt == null ? LocalDate.now() : cancelledAt;
    this.cancellationVoucherNumber = cancellationVoucherNumber == null ? "" : cancellationVoucherNumber.trim();
  }

  public void registerPayment(LocalDate paidAt, int amount, String reference) {
    registerPaymentMinor(paidAt, toMinorUnits(amount, "paymentAmount"), reference);
  }

  public void registerPaymentMinor(LocalDate paidAt, long amountMinor, String reference) {
    LocalDate paymentDate = paidAt == null ? LocalDate.now() : paidAt;
    if ("cancelled".equals(status) || amountMinor <= 0L || paidAmountMinorValue() < 0L) {
      throw new IllegalArgumentException("Supplier payment conflicts with invoice status or remaining amount.");
    }
    long newPaidAmountMinor = Math.addExact(paidAmountMinorValue(), amountMinor);
    if (newPaidAmountMinor > totalAmountMinorValue()) {
      throw new IllegalArgumentException("Supplier payment conflicts with invoice status or remaining amount.");
    }
    this.paidAmountMinor = newPaidAmountMinor;
    this.paidAmount = BigDecimal.valueOf(newPaidAmountMinor, 2);
    this.paymentReference = reference == null ? "" : reference.trim();
    this.paidAt = paymentDate;
    this.status = getRemainingAmountMinor() == 0 ? "paid" : "partial";

    String historyLine = paymentHistoryLineMinor(paymentDate, amountMinor, this.paymentReference);
    this.paymentHistory = (paymentHistory == null || paymentHistory.isBlank())
        ? historyLine
        : paymentHistory + "\n" + historyLine;
    this.paymentRows.add(SupplierPayment.ofMinor(this, paymentDate, amountMinor, this.paymentReference));
  }

  public boolean hasPayment(LocalDate paidAt, int amount, String reference) {
    return hasPaymentMinor(paidAt, toMinorUnits(amount, "paymentAmount"), reference);
  }

  public boolean hasPaymentMinor(LocalDate paidAt, long amountMinor, String reference) {
    String normalizedReference = normalizeReference(reference);
    if (normalizedReference.isBlank()) {
      return false;
    }

    LocalDate paymentDate = paidAt == null ? LocalDate.now() : paidAt;
    String expectedPrefix = paymentDate + " - " + formatHistoryAmount(amountMinor) + " SEK";

    if (this.paymentRows.stream()
        .anyMatch(payment -> payment.getPaymentDate() != null
            && payment.getPaymentDate().equals(paymentDate)
            && payment.getAmountMinorValue() == amountMinor
            && normalizeReference(payment.getReference()).equals(normalizedReference))) {
      return true;
    }

    String[] historyLines = paymentHistory == null ? new String[0] : paymentHistory.split("\\R");

    for (String historyLine : historyLines) {
      if (!historyLine.startsWith(expectedPrefix)) {
        continue;
      }

      String lineReference = historyLine.length() > expectedPrefix.length()
          ? historyLine.substring(expectedPrefix.length()).replaceFirst("^\\s+-\\s+", "")
          : "";
      if (normalizeReference(lineReference).equals(normalizedReference)) {
        return true;
      }
    }

    return false;
  }

  /** Structured rows are authoritative for new payments; legacy text remains read-only fallback. */
  List<SupplierPayment> getPaymentRows() {
    return paymentRows;
  }

  /** Public read model for the structured payment history; legacy text remains for compatibility. */
  @com.fasterxml.jackson.annotation.JsonProperty("payments")
  public List<SupplierPayment> getPayments() {
    return List.copyOf(paymentRows);
  }

  private String paymentHistoryLineMinor(LocalDate paymentDate, long amountMinor, String reference) {
    String historyLine = paymentDate + " - " + formatHistoryAmount(amountMinor) + " SEK";
    if (reference != null && !reference.isBlank()) {
      historyLine += " - " + reference.trim();
    }
    return historyLine;
  }

  private static String formatHistoryAmount(long amountMinor) {
    if (amountMinor % 100L == 0L) {
      return String.valueOf(amountMinor / 100L);
    }
    return BigDecimal.valueOf(amountMinor, 2).toPlainString();
  }

  private String normalizeReference(String reference) {
    return reference == null ? "" : reference.trim().toLowerCase();
  }

  private static long toMinorUnits(BigDecimal amount, String field) {
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Supplier invoice " + field + " is outside the supported money range.", exception);
    }
  }

  private static long toMinorUnits(int amount, String field) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Supplier invoice " + field + " is outside the supported money range.", exception);
    }
  }

  private static int wholeKrona(long amountMinor, String field) {
    if (amountMinor % 100L != 0) {
      throw new IllegalStateException("Supplier invoice " + field + " contains ore that the legacy API cannot represent.");
    }
    try {
      return Math.toIntExact(amountMinor / 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalStateException("Supplier invoice " + field + " is outside the supported whole-krona API range.", exception);
    }
  }

  private long totalAmountMinorValue() {
    return minorValue(totalAmountMinor, totalAmount, "totalAmount");
  }

  private long paidAmountMinorValue() {
    return minorValue(paidAmountMinor, paidAmount, "paidAmount");
  }

  private static long minorValue(Long shadow, BigDecimal legacy, String field) {
    return shadow == null ? toMinorUnits(legacy, field) : shadow;
  }

  @PostLoad
  private void synchronizeMinorUnitShadowsFromLegacy() {
    // Legacy whole-krona columns remain authoritative during the staged migration.
    synchronizeMinorUnits();
  }

  @PrePersist
  @PreUpdate
  private void synchronizeMinorUnits() {
    totalAmountMinor = toMinorUnits(totalAmount, "totalAmount");
    vatAmountMinor = toMinorUnits(vatAmount, "vatAmount");
    netAmountMinor = toMinorUnits(netAmount, "netAmount");
    paidAmountMinor = toMinorUnits(paidAmount, "paidAmount");
  }

  private String clean(String value) {
    return value == null ? "" : value.trim();
  }
}
