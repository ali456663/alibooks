package se.cloudshop.order;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import se.cloudshop.customer.Customer;
import se.cloudshop.product.Product;

@Entity
@Table(name = "customer_orders")
public class Order {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String customerName;
  private String invoiceNumber;
  private LocalDate invoiceDate;
  private LocalDate dueDate;
  private int paymentTermsDays;
  @Column(nullable = false, columnDefinition = "boolean default true")
  private boolean fTaxApproved = true;
  private String ocrNumber;
  private String plusGiro;
  private String paymentRecipient;
  private LocalDate paidDate;
  @Column(name = "paid_amount", precision = 19, scale = 2)
  private java.math.BigDecimal paidAmount = java.math.BigDecimal.ZERO.setScale(2);
  @Column(name = "paid_amount_minor")
  private Long paidAmountMinor;
  private String paymentReference;
  private LocalDate refundDate;
  @Column(name = "refunded_amount", precision = 19, scale = 2)
  private java.math.BigDecimal refundedAmount = java.math.BigDecimal.ZERO.setScale(2);
  @Column(name = "refunded_amount_minor")
  private Long refundedAmountMinor;
  private String refundReference;
  private LocalDate reminderSentDate;

  @ManyToOne
  private Customer customer;

  @ManyToOne
  private Product product;

  private Instant createdAt;
  private String status;
  @Column(name = "net_amount", precision = 19, scale = 2)
  private java.math.BigDecimal netAmount = java.math.BigDecimal.ZERO.setScale(2);
  @Column(name = "net_amount_minor")
  private Long netAmountMinor;
  @Column(name = "vat_amount", precision = 19, scale = 2)
  private java.math.BigDecimal vatAmount = java.math.BigDecimal.ZERO.setScale(2);
  @Column(name = "vat_amount_minor")
  private Long vatAmountMinor;
  @Column(name = "total_amount", precision = 19, scale = 2)
  private java.math.BigDecimal totalAmount = java.math.BigDecimal.ZERO.setScale(2);
  @Column(name = "total_amount_minor")
  private Long totalAmountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  @jakarta.persistence.Column(nullable = false, columnDefinition = "integer default 25")
  private int vatPercent = 25;
  private int quantity = 1;
  @Column(name = "ordinary_price", precision = 19, scale = 2)
  private java.math.BigDecimal ordinaryPrice = java.math.BigDecimal.ZERO.setScale(2);
  @Column(name = "ordinary_price_minor")
  private Long ordinaryPriceMinor;
  @Column(name = "discount_amount", precision = 19, scale = 2)
  private java.math.BigDecimal discountAmount = java.math.BigDecimal.ZERO.setScale(2);
  @Column(name = "discount_amount_minor")
  private Long discountAmountMinor;
  private String discountLabel;
  private String stripeCheckoutSessionId;
  @Column(nullable = false, columnDefinition = "boolean default false")
  private boolean creditInvoice = false;
  private Long creditedInvoiceId;
  @Transient
  private String creditedInvoiceNumber;

  @jakarta.persistence.Convert(converter = se.cloudshop.invoice.InvoiceDocumentSnapshotConverter.class)
  @Column(name = "document_snapshot", columnDefinition = "text")
  private se.cloudshop.invoice.InvoiceDocumentSnapshot documentSnapshot;

  @com.fasterxml.jackson.annotation.JsonIgnore
  public se.cloudshop.invoice.InvoiceDocumentSnapshot getDocumentSnapshot() {
    return documentSnapshot;
  }

  public boolean isDocumentSnapshotAvailable() {
    return documentSnapshot != null;
  }

  public void captureDocumentSnapshot(se.cloudshop.settings.AppSettings settings) {
    if (documentSnapshot != null || !"DRAFT".equals(status)) {
      throw new IllegalStateException("Only a new draft may capture invoice document data once.");
    }
    documentSnapshot = se.cloudshop.invoice.InvoiceDocumentSnapshot.capture(this, settings);
    fTaxApproved = documentSnapshot.fTaxApproved();
  }

  public void refreshDraftIssuerSnapshot(se.cloudshop.settings.AppSettings settings) {
    if (!"DRAFT".equals(status)) {
      throw new IllegalStateException("Issuer details can only be refreshed before invoice issuance.");
    }
    se.cloudshop.invoice.InvoiceDocumentSnapshot current = se.cloudshop.invoice.InvoiceDocumentSnapshot.capture(this, settings);
    documentSnapshot = documentSnapshot == null ? current : documentSnapshot.withIssuerDetails(current);
    fTaxApproved = documentSnapshot.fTaxApproved();
  }

  @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
  private List<InvoicePayment> payments = new ArrayList<>();

  @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
  private Set<InvoiceReminder> reminders = new HashSet<>();

  public Order() {
  }

  public Order(String customerName, Product product, Instant createdAt) {
    this(customerName, product, createdAt, 1);
  }

  public Order(String customerName, Product product, Instant createdAt, int quantity) {
    this.customerName = customerName;
    this.product = product;
    this.createdAt = createdAt;
    this.status = "DRAFT";
    this.invoiceDate = LocalDate.now();
    this.paymentTermsDays = 30;
    this.dueDate = this.invoiceDate.plusDays(paymentTermsDays);
    this.fTaxApproved = true;
    this.quantity = normalizeQuantity(quantity);
    calculateAmounts(product);
    this.paidAmountMinor = 0L;
    this.refundedAmountMinor = 0L;
  }

  public Order(Customer customer, Product product, Instant createdAt) {
    this(customer, product, createdAt, 1);
  }

  public Order(Customer customer, Product product, Instant createdAt, int quantity) {
    this.customer = customer;
    this.customerName = customer.getName();
    this.product = product;
    this.createdAt = createdAt;
    this.status = "DRAFT";
    this.invoiceDate = LocalDate.now();
    this.paymentTermsDays = 30;
    this.dueDate = this.invoiceDate.plusDays(paymentTermsDays);
    this.fTaxApproved = true;
    this.quantity = normalizeQuantity(quantity);
    calculateAmounts(product);
    this.paidAmountMinor = 0L;
    this.refundedAmountMinor = 0L;
  }

  public Long getId() {
    return id;
  }

  public static Order draftFromInvoiceSnapshot(Order original, Instant createdAt) {
    // A credit must use historical invoice values, not the product's current price.
    Order copy = new Order();
    copy.customer = original.customer;
    copy.customerName = original.customerName;
    copy.product = original.product;
    copy.createdAt = createdAt;
    copy.status = "DRAFT";
    copy.invoiceDate = LocalDate.now();
    copy.dueDate = original.dueDate;
    copy.paymentTermsDays = original.paymentTermsDays;
    copy.fTaxApproved = original.fTaxApproved;
    copy.quantity = original.getQuantity();
    copy.ordinaryPrice = original.ordinaryPrice;
    copy.ordinaryPriceMinor = original.ordinaryPriceMinorValue();
    copy.discountAmount = original.discountAmount;
    copy.discountAmountMinor = original.discountAmountMinorValue();
    copy.discountLabel = original.discountLabel;
    copy.vatPercent = original.vatPercent;
    copy.creditedInvoiceNumber = original.invoiceNumber;
    copy.documentSnapshot = original.documentSnapshot == null ? null
        : original.documentSnapshot.withCreditedInvoiceNumber(original.invoiceNumber);
    copy.setAmountsMinor(original.netAmountMinorValue(), original.vatAmountMinorValue(), original.totalAmountMinorValue());
    copy.paidAmountMinor = 0L;
    copy.refundedAmountMinor = 0L;
    return copy;
  }

  public String getCustomerName() {
    return customerName;
  }

  public String getInvoiceNumber() {
    return invoiceNumber;
  }

  public void setInvoiceNumber(String invoiceNumber) {
    this.invoiceNumber = invoiceNumber;
  }

  public LocalDate getInvoiceDate() {
    return invoiceDate;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public void setDueDate(LocalDate dueDate) {
    this.dueDate = dueDate;
  }

  public int getPaymentTermsDays() {
    return paymentTermsDays;
  }

  public void setPaymentTermsDays(int paymentTermsDays) {
    this.paymentTermsDays = paymentTermsDays;
  }

  public boolean isFTaxApproved() {
    return fTaxApproved;
  }

  public String getOcrNumber() {
    return ocrNumber;
  }

  public void setOcrNumber(String ocrNumber) {
    this.ocrNumber = ocrNumber;
  }

  public String getPlusGiro() {
    return plusGiro;
  }

  public void setPlusGiro(String plusGiro) {
    this.plusGiro = plusGiro;
  }

  public String getPaymentRecipient() {
    return paymentRecipient;
  }

  public void setPaymentRecipient(String paymentRecipient) {
    this.paymentRecipient = paymentRecipient;
  }

  public LocalDate getPaidDate() {
    return paidDate;
  }

  public java.math.BigDecimal getPaidAmount() {
    return paidAmount;
  }

  public String getPaymentReference() {
    return paymentReference;
  }

  public LocalDate getRefundDate() {
    return refundDate;
  }

  public java.math.BigDecimal getRefundedAmount() {
    return refundedAmount;
  }

  public String getRefundReference() {
    return refundReference;
  }

  public LocalDate getReminderSentDate() {
    return reminderSentDate;
  }

  public void setReminderSentDate(LocalDate reminderSentDate) {
    this.reminderSentDate = reminderSentDate;
  }

  public void addReminder(String method, String status, String recipientEmail) {
    this.reminderSentDate = LocalDate.now();
    addReminderHistory(method, status, recipientEmail);
  }

  public void addReminderHistory(String method, String status, String recipientEmail) {
    this.reminders.add(new InvoiceReminder(this, method, status, recipientEmail));
  }

  public boolean hasReminder(String method, String status) {
    return this.reminders.stream()
        .anyMatch(reminder -> method.equals(reminder.getMethod()) && status.equals(reminder.getStatus()));
  }

  public java.math.BigDecimal getRemainingAmount() {
    return java.math.BigDecimal.valueOf(getOpenAmountMinor(), 2);
  }

  /** What is still to be paid, in ore: zero for drafts, credited invoices and credit notes. */
  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getOpenAmountMinor() {
    if ("DRAFT".equals(status) || "CREDITED".equals(status) || creditInvoice) {
      return 0L;
    }
    return getRemainingAmountMinor();
  }

  public boolean hasRemainingAmount() {
    if ("DRAFT".equals(status) || "CREDITED".equals(status) || creditInvoice) {
      return false;
    }
    return getRemainingAmountMinor() > 0;
  }

  public java.math.BigDecimal getRefundableAmount() {
    return java.math.BigDecimal.valueOf(getRefundableAmountMinor(), 2);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getRefundableAmountMinor() {
    if (!"CREDITED".equals(status)) {
      return 0L;
    }
    return Math.max(paidAmountMinorValue() - refundedAmountMinorValue(), 0L);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getRemainingAmountMinor() {
    return Math.max(totalAmountMinorValue() - paidAmountMinorValue(), 0L);
  }

  public void registerPaymentMinor(LocalDate paidDate, long paymentAmountMinor, String paymentReference) {
    if (paymentAmountMinor <= 0) {
      throw new IllegalArgumentException("Payment amount must be greater than zero.");
    }
    long newPaidAmountMinor = Math.addExact(paidAmountMinorValue(), paymentAmountMinor);
    if (newPaidAmountMinor > totalAmountMinorValue()) {
      throw new IllegalArgumentException("Payment amount cannot be greater than the remaining invoice amount.");
    }
    this.paidDate = paidDate;
    this.paidAmountMinor = newPaidAmountMinor;
    this.paidAmount = java.math.BigDecimal.valueOf(newPaidAmountMinor, 2);
    this.paymentReference = paymentReference;
    this.status = newPaidAmountMinor >= totalAmountMinorValue() ? "PAID" : "PARTIALLY_PAID";
    this.payments.add(InvoicePayment.ofMinor(this, paidDate, paymentAmountMinor, paymentReference));
  }

  public boolean hasPaymentMinor(LocalDate paymentDate, long paymentAmountMinor, String paymentReference) {
    String normalizedReference = normalizePaymentReference(paymentReference);
    if (normalizedReference.isBlank()) {
      return false;
    }

    return this.payments.stream()
        .anyMatch(payment -> payment.getPaymentDate() != null
            && payment.getPaymentDate().equals(paymentDate)
            && payment.getAmountMinorValue() == paymentAmountMinor
            && normalizePaymentReference(payment.getReference()).equals(normalizedReference));
  }

  public void registerRefundMinor(LocalDate refundDate, long refundAmountMinor, String refundReference) {
    if (refundAmountMinor <= 0) {
      throw new IllegalArgumentException("Refund amount must be greater than zero.");
    }
    long newRefundedAmountMinor = Math.addExact(refundedAmountMinorValue(), refundAmountMinor);
    if (newRefundedAmountMinor > paidAmountMinorValue()) {
      throw new IllegalArgumentException("Refund amount cannot be greater than the refundable invoice amount.");
    }
    this.refundDate = refundDate;
    this.refundedAmountMinor = newRefundedAmountMinor;
    this.refundedAmount = java.math.BigDecimal.valueOf(newRefundedAmountMinor, 2);
    this.refundReference = refundReference;
  }

  public List<InvoicePayment> getPayments() {
    return payments;
  }

  public Set<InvoiceReminder> getReminders() {
    return reminders;
  }

  public Customer getCustomer() {
    return customer;
  }

  public Product getProduct() {
    return product;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public java.math.BigDecimal getNetAmount() {
    return netAmount;
  }

  public java.math.BigDecimal getVatAmount() {
    return vatAmount;
  }

  public int getVatPercent() {
    return vatPercent;
  }

  public java.math.BigDecimal getTotalAmount() {
    return totalAmount;
  }

  public int getQuantity() {
    return quantity <= 0 ? 1 : quantity;
  }

  public java.math.BigDecimal getOrdinaryPrice() {
    return ordinaryPrice;
  }

  public java.math.BigDecimal getDiscountAmount() {
    return discountAmount;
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

  public Long getPaidAmountMinor() {
    return paidAmountMinor;
  }

  public Long getRefundedAmountMinor() {
    return refundedAmountMinor;
  }

  public Long getOrdinaryPriceMinor() {
    return ordinaryPriceMinor;
  }

  public Long getDiscountAmountMinor() {
    return discountAmountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public String getDiscountLabel() {
    return discountLabel;
  }

  public boolean isCreditInvoice() {
    return creditInvoice;
  }

  public void setCreditInvoice(boolean creditInvoice) {
    this.creditInvoice = creditInvoice;
  }

  public Long getCreditedInvoiceId() {
    return creditedInvoiceId;
  }

  public void setCreditedInvoiceId(Long creditedInvoiceId) {
    this.creditedInvoiceId = creditedInvoiceId;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getCreditedInvoiceNumber() {
    return creditedInvoiceNumber;
  }

  public void setCreditedInvoiceNumber(String creditedInvoiceNumber) {
    this.creditedInvoiceNumber = creditedInvoiceNumber;
  }

  /** Whole-krona amounts, for tests and legacy callers. */
  public void setAmounts(int netAmount, int vatAmount, int totalAmount) {
    setAmountsMinor(toMinorUnits(netAmount, "netAmount"), toMinorUnits(vatAmount, "vatAmount"),
        toMinorUnits(totalAmount, "totalAmount"));
  }

  /** Largest invoice amount, in ore: the same 2,147,483,647 SEK ceiling as the other documents. */
  static final long MAX_AMOUNT_MINOR = Integer.MAX_VALUE * 100L;

  public void setAmountsMinor(long netMinor, long vatMinor, long totalMinor) {
    if (Math.abs(netMinor) > MAX_AMOUNT_MINOR || Math.abs(vatMinor) > MAX_AMOUNT_MINOR
        || Math.abs(totalMinor) > MAX_AMOUNT_MINOR) {
      throw new ArithmeticException("Invoice amount exceeds the supported range.");
    }
    if (Math.addExact(netMinor, vatMinor) != totalMinor) {
      throw new IllegalArgumentException("Invoice total must equal net amount plus VAT amount.");
    }

    boolean hasPositiveAmount = netMinor > 0 || vatMinor > 0 || totalMinor > 0;
    boolean hasNegativeAmount = netMinor < 0 || vatMinor < 0 || totalMinor < 0;
    if (hasPositiveAmount && hasNegativeAmount) {
      throw new IllegalArgumentException("Invoice amounts must not mix positive and negative values.");
    }

    this.netAmountMinor = netMinor;
    this.vatAmountMinor = vatMinor;
    this.totalAmountMinor = totalMinor;
    this.netAmount = java.math.BigDecimal.valueOf(netMinor, 2);
    this.vatAmount = java.math.BigDecimal.valueOf(vatMinor, 2);
    this.totalAmount = java.math.BigDecimal.valueOf(totalMinor, 2);
  }

  public String getStripeCheckoutSessionId() {
    return stripeCheckoutSessionId;
  }

  public void setStripeCheckoutSessionId(String stripeCheckoutSessionId) {
    this.stripeCheckoutSessionId = stripeCheckoutSessionId;
  }

  private void calculateAmounts(Product product) {
    int invoiceQuantity = getQuantity();
    long priceMinor = product.getPriceMinorValue();
    long effectiveMinor = product.getEffectivePriceMinor();
    if (priceMinor < 0 || effectiveMinor < 0) {
      throw new IllegalArgumentException("Invoice prices must not be negative.");
    }
    if (!se.cloudshop.product.VatRate.isSupported(product.getVatPercent())) {
      throw new IllegalArgumentException("Unsupported invoice VAT rate.");
    }
    this.ordinaryPriceMinor = Math.multiplyExact(priceMinor, (long) invoiceQuantity);
    long netMinor = Math.multiplyExact(effectiveMinor, (long) invoiceQuantity);
    this.discountAmountMinor = Math.max(this.ordinaryPriceMinor - netMinor, 0L);
    this.ordinaryPrice = java.math.BigDecimal.valueOf(this.ordinaryPriceMinor, 2);
    this.discountAmount = java.math.BigDecimal.valueOf(this.discountAmountMinor, 2);
    this.discountLabel = product.getDiscountLabel();
    this.vatPercent = product.getVatPercent();
    // VAT on the invoice is the net times the rate, rounded once to whole ore (half up).
    // See docs/ore-migrering-plan.md: the rounding rule is to be confirmed by the accountant.
    long vatMinor = se.cloudshop.money.OreMath.roundedRatio(netMinor, vatPercent, 100L);
    setAmountsMinor(netMinor, vatMinor, Math.addExact(netMinor, vatMinor));
  }

  private static long toMinorUnits(java.math.BigDecimal amount, String field) {
    if (amount == null) {
      return 0L;
    }
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Invoice " + field + " must be a whole number of ore.", exception);
    }
  }

  private static long toMinorUnits(int amount, String field) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Invoice " + field + " is outside the supported money range.", exception);
    }
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long totalAmountMinorValue() {
    return minorValue(totalAmountMinor, totalAmount);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long netAmountMinorValue() {
    return minorValue(netAmountMinor, netAmount);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long vatAmountMinorValue() {
    return minorValue(vatAmountMinor, vatAmount);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long paidAmountMinorValue() {
    return minorValue(paidAmountMinor, paidAmount);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long refundedAmountMinorValue() {
    return minorValue(refundedAmountMinor, refundedAmount);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long ordinaryPriceMinorValue() {
    return minorValue(ordinaryPriceMinor, ordinaryPrice);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long discountAmountMinorValue() {
    return minorValue(discountAmountMinor, discountAmount);
  }

  // The ore shadow is the authority; a shadow that contradicts the kronor amount is an integrity error.
  private static long minorValue(Long shadow, java.math.BigDecimal legacy) {
    if (shadow == null) {
      return toMinorUnits(legacy, "amount");
    }
    if (legacy != null && toMinorUnits(legacy, "amount") != shadow) {
      throw new OrderMoneyIntegrityException();
    }
    return shadow;
  }

  @PostLoad
  void validateMinorUnitShadow() {
    if (!"SEK".equals(currencyCode)
        || !matches(netAmountMinor, netAmount)
        || !matches(vatAmountMinor, vatAmount)
        || !matches(totalAmountMinor, totalAmount)
        || !matches(paidAmountMinor, paidAmount)
        || !matches(refundedAmountMinor, refundedAmount)
        || !matches(ordinaryPriceMinor, ordinaryPrice)
        || !matches(discountAmountMinor, discountAmount)) {
      throw new OrderMoneyIntegrityException();
    }
  }

  @PrePersist
  void initializeMinorUnits() {
    if (netAmountMinor == null) netAmountMinor = toMinorUnits(netAmount, "netAmount");
    if (vatAmountMinor == null) vatAmountMinor = toMinorUnits(vatAmount, "vatAmount");
    if (totalAmountMinor == null) totalAmountMinor = toMinorUnits(totalAmount, "totalAmount");
    if (paidAmountMinor == null) paidAmountMinor = toMinorUnits(paidAmount, "paidAmount");
    if (refundedAmountMinor == null) refundedAmountMinor = toMinorUnits(refundedAmount, "refundedAmount");
    if (ordinaryPriceMinor == null) ordinaryPriceMinor = toMinorUnits(ordinaryPrice, "ordinaryPrice");
    if (discountAmountMinor == null) discountAmountMinor = toMinorUnits(discountAmount, "discountAmount");
    validateMinorUnitShadow();
  }

  @PreUpdate
  void validateMinorUnitsBeforeUpdate() {
    validateMinorUnitShadow();
  }

  private static boolean matches(Long shadow, java.math.BigDecimal legacy) {
    if (shadow == null || legacy == null) {
      return false;
    }
    try {
      return shadow == legacy.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      return false;
    }
  }

  private int normalizeQuantity(int quantity) {
    return quantity <= 0 ? 1 : quantity;
  }

  private String normalizePaymentReference(String reference) {
    return reference == null ? "" : reference.trim().toLowerCase();
  }
}
