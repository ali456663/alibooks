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
  // numeric(19,2) since step 4 of the ore migration; always equal to the ore shadow / 100.
  @Column(name = "total_amount", precision = 19, scale = 2)
  private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "vat_amount", precision = 19, scale = 2)
  private BigDecimal vatAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "net_amount", precision = 19, scale = 2)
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
  @Column(name = "paid_amount", precision = 19, scale = 2)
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
    this(supplier, invoiceDate, dueDate, description, reference, toMinorUnits(totalAmount, "totalAmount"),
        toMinorUnits(vatAmount, "vatAmount"), category, selfBilling, buyerName, buyerReference, approvalReference);
  }

  /** Amounts in ore. Net is total - VAT, exactly; a VAT larger than the total is refused. */
  public SupplierInvoice(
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
    if (totalAmountMinor < 0 || vatAmountMinor < 0 || vatAmountMinor > totalAmountMinor) {
      throw new IllegalArgumentException("Supplier invoice amounts must be nonnegative and VAT cannot exceed the total.");
    }
    this.supplier = supplier;
    this.supplierName = supplier.getName();
    this.supplierEmail = supplier.getEmail();
    this.supplierOrgNumber = supplier.getOrgNumber();
    this.invoiceDate = invoiceDate;
    this.dueDate = dueDate;
    this.description = description;
    this.reference = reference;
    this.totalAmountMinor = totalAmountMinor;
    this.vatAmountMinor = vatAmountMinor;
    this.netAmountMinor = totalAmountMinor - vatAmountMinor;
    this.totalAmount = kronor(this.totalAmountMinor);
    this.vatAmount = kronor(this.vatAmountMinor);
    this.netAmount = kronor(this.netAmountMinor);
    this.category = category;
    this.status = "unpaid";
    this.paidAmount = kronor(0L);
    this.paidAmountMinor = 0L;
    this.paymentReference = "";
    this.paymentHistory = "";
    this.selfBilling = selfBilling;
    this.buyerName = clean(buyerName);
    this.buyerReference = clean(buyerReference);
    this.approvalReference = clean(approvalReference);
    this.createdAt = Instant.now();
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

  /** Kronor with two decimals, equal to {@link #getTotalAmountMinor()} / 100. */
  public BigDecimal getTotalAmount() {
    return totalAmount;
  }

  public BigDecimal getVatAmount() {
    return vatAmount;
  }

  public BigDecimal getNetAmount() {
    return netAmount;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getTotalAmountMinorValue() {
    return totalAmountMinorValue();
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getVatAmountMinorValue() {
    return minorValue(vatAmountMinor, vatAmount, "vatAmount");
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getNetAmountMinorValue() {
    return minorValue(netAmountMinor, netAmount, "netAmount");
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getPaidAmountMinorValue() {
    return paidAmountMinorValue();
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

  public BigDecimal getPaidAmount() {
    return paidAmount;
  }

  public Long getPaidAmountMinor() {
    return paidAmountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public BigDecimal getRemainingAmount() {
    return kronor(getRemainingAmountMinor());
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

  /** Registers a payment in ore. */
  public void registerPaymentMinor(LocalDate paidAt, long amountMinor, String reference) {
    LocalDate paymentDate = paidAt == null ? LocalDate.now() : paidAt;
    if ("cancelled".equals(status) || amountMinor <= 0 || paidAmountMinorValue() < 0) {
      throw new IllegalArgumentException("Supplier payment conflicts with invoice status or remaining amount.");
    }
    long newPaidAmountMinor = Math.addExact(paidAmountMinorValue(), amountMinor);
    if (newPaidAmountMinor > totalAmountMinorValue()) {
      throw new IllegalArgumentException("Supplier payment conflicts with invoice status or remaining amount.");
    }
    this.paidAmountMinor = newPaidAmountMinor;
    this.paidAmount = kronor(newPaidAmountMinor);
    this.paymentReference = reference == null ? "" : reference.trim();
    this.paidAt = paymentDate;
    this.status = getRemainingAmountMinor() == 0 ? "paid" : "partial";

    String historyLine = paymentHistoryLine(paymentDate, amountMinor, this.paymentReference);
    this.paymentHistory = (paymentHistory == null || paymentHistory.isBlank())
        ? historyLine
        : paymentHistory + "\n" + historyLine;
    this.paymentRows.add(new SupplierPayment(this, paymentDate, amountMinor, this.paymentReference));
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
    String expectedPrefix = paymentDate + " - " + historyAmount(amountMinor) + " SEK";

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

  // Whole kronor keep the legacy text format ("125 SEK"); ore are written as "125.50 SEK".
  // Structured payment rows, not this text, are authoritative for new payments.
  private static String historyAmount(long amountMinor) {
    return amountMinor % 100 == 0 ? String.valueOf(amountMinor / 100) : kronor(amountMinor).toPlainString();
  }

  private String paymentHistoryLine(LocalDate paymentDate, long amountMinor, String reference) {
    String historyLine = paymentDate + " - " + historyAmount(amountMinor) + " SEK";
    if (reference != null && !reference.isBlank()) {
      historyLine += " - " + reference.trim();
    }
    return historyLine;
  }

  private String normalizeReference(String reference) {
    return reference == null ? "" : reference.trim().toLowerCase();
  }

  private static long toMinorUnits(int amount, String field) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Supplier invoice " + field + " is outside the supported money range.", exception);
    }
  }

  private static BigDecimal kronor(long amountMinor) {
    return BigDecimal.valueOf(amountMinor, 2);
  }

  // Exact: more than two decimals or a value outside the long range is refused, never rounded.
  private static long toMinorUnits(BigDecimal amount, String field) {
    if (amount == null) {
      throw new IllegalArgumentException("Supplier invoice " + field + " is required.");
    }
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Supplier invoice " + field + " must be a whole number of ore within the supported range.", exception);
    }
  }

  private long totalAmountMinorValue() {
    return minorValue(totalAmountMinor, totalAmount, "totalAmount");
  }

  private long paidAmountMinorValue() {
    return minorValue(paidAmountMinor, paidAmount, "paidAmount");
  }

  private static long minorValue(Long shadow, BigDecimal legacy, String field) {
    if (shadow == null) {
      return toMinorUnits(legacy, field);
    }
    // Both forms are stored; if they disagree neither can be trusted, so nothing is shown or booked.
    if (legacy != null && toMinorUnits(legacy, field) != shadow) {
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
          "Supplier invoice " + field + " has contradicting kronor and ore values. Run the money verifier before continuing.");
    }
    return shadow;
  }

  @PostLoad
  private void synchronizeMinorUnitShadowsFromLegacy() {
    // The kronor columns are authoritative; only absent shadows are filled. A contradiction
    // is never repaired here (the database guard and the money verifier block it).
    if (totalAmountMinor == null) totalAmountMinor = toMinorUnits(totalAmount, "totalAmount");
    if (vatAmountMinor == null) vatAmountMinor = toMinorUnits(vatAmount, "vatAmount");
    if (netAmountMinor == null) netAmountMinor = toMinorUnits(netAmount, "netAmount");
    if (paidAmountMinor == null) paidAmountMinor = toMinorUnits(paidAmount, "paidAmount");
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
