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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import se.cloudshop.customer.Customer;
import se.cloudshop.product.Product;
import se.cloudshop.money.WholeKronaMath;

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
  @Column(precision = 19, scale = 2)
  private BigDecimal paidAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "paid_amount_minor")
  private Long paidAmountMinor;
  private String paymentReference;
  private LocalDate refundDate;
  @Column(precision = 19, scale = 2)
  private BigDecimal refundedAmount = BigDecimal.ZERO.setScale(2);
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
  @Column(precision = 19, scale = 2)
  private BigDecimal netAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "net_amount_minor")
  private Long netAmountMinor;
  @Column(precision = 19, scale = 2)
  private BigDecimal vatAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "vat_amount_minor")
  private Long vatAmountMinor;
  @Column(precision = 19, scale = 2)
  private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);
  @Column(name = "total_amount_minor")
  private Long totalAmountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  @jakarta.persistence.Column(nullable = false, columnDefinition = "integer default 25")
  private int vatPercent = 25;
  private int quantity = 1;
  @Column(precision = 19, scale = 2)
  private BigDecimal ordinaryPrice = BigDecimal.ZERO.setScale(2);
  @Column(name = "ordinary_price_minor")
  private Long ordinaryPriceMinor;
  @Column(precision = 19, scale = 2)
  private BigDecimal discountAmount = BigDecimal.ZERO.setScale(2);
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
    copy.ordinaryPriceMinor = original.ordinaryPriceMinor;
    copy.discountAmount = original.discountAmount;
    copy.discountAmountMinor = original.discountAmountMinor;
    copy.discountLabel = original.discountLabel;
    copy.vatPercent = original.vatPercent;
    copy.creditedInvoiceNumber = original.invoiceNumber;
    copy.documentSnapshot = original.documentSnapshot == null ? null
        : original.documentSnapshot.withCreditedInvoiceNumber(original.invoiceNumber);
    copy.setAmountsMinor(original.netAmountMinorValue(), original.vatAmountMinorValue(), original.totalAmountMinorValue());
    copy.paidAmount = BigDecimal.ZERO.setScale(2);
    copy.paidAmountMinor = 0L;
    copy.refundedAmount = BigDecimal.ZERO.setScale(2);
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

  public int getPaidAmount() {
    return wholeKronaTruncated(paidAmount);
  }

  public String getPaymentReference() {
    return paymentReference;
  }

  public LocalDate getRefundDate() {
    return refundDate;
  }

  public int getRefundedAmount() {
    return wholeKronaTruncated(refundedAmount);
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

  public int getRemainingAmount() {
    if ("DRAFT".equals(status) || "CREDITED".equals(status) || creditInvoice) {
      return 0;
    }

    return Math.toIntExact(getRemainingAmountMinor() / 100L);
  }

  public boolean hasRemainingAmount() {
    if ("DRAFT".equals(status) || "CREDITED".equals(status) || creditInvoice) {
      return false;
    }
    return getRemainingAmountMinor() > 0;
  }

  public int getRefundableAmount() {
    return Math.toIntExact(getRefundableAmountMinor() / 100L);
  }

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

  public void registerPayment(LocalDate paidDate, int paymentAmount, String paymentReference) {
    registerPaymentMinor(paidDate, toMinorUnits(paymentAmount, "paymentAmount"), paymentReference);
  }

  public void registerPaymentMinor(LocalDate paidDate, long paymentAmountMinor, String paymentReference) {
    if (paymentAmountMinor <= 0L) {
      throw new IllegalArgumentException("Payment amount must be greater than zero.");
    }
    long newPaidAmountMinor = Math.addExact(paidAmountMinorValue(), paymentAmountMinor);
    if (newPaidAmountMinor > totalAmountMinorValue()) {
      throw new IllegalArgumentException("Payment amount cannot be greater than the remaining invoice amount.");
    }
    this.paidDate = paidDate;
    this.paidAmountMinor = newPaidAmountMinor;
    this.paidAmount = fromMinorUnits(newPaidAmountMinor);
    this.paymentReference = paymentReference;
    this.status = newPaidAmountMinor >= totalAmountMinorValue() ? "PAID" : "PARTIALLY_PAID";
    this.payments.add(InvoicePayment.ofMinor(this, paidDate, paymentAmountMinor, paymentReference));
  }

  public boolean hasPayment(LocalDate paymentDate, int paymentAmount, String paymentReference) {
    return hasPaymentMinor(paymentDate, toMinorUnits(paymentAmount, "paymentAmount"), paymentReference);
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

  public void registerRefund(LocalDate refundDate, int refundAmount, String refundReference) {
    registerRefundMinor(refundDate, toMinorUnits(refundAmount, "refundAmount"), refundReference);
  }

  public void registerRefundMinor(LocalDate refundDate, long refundAmountMinor, String refundReference) {
    if (refundAmountMinor <= 0L) {
      throw new IllegalArgumentException("Refund amount must be greater than zero.");
    }
    long newRefundedAmountMinor = Math.addExact(refundedAmountMinorValue(), refundAmountMinor);
    if (newRefundedAmountMinor > paidAmountMinorValue()) {
      throw new IllegalArgumentException("Refund amount cannot be greater than the refundable invoice amount.");
    }
    this.refundDate = refundDate;
    this.refundedAmountMinor = newRefundedAmountMinor;
    this.refundedAmount = fromMinorUnits(newRefundedAmountMinor);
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

  public int getNetAmount() {
    return wholeKronaTruncated(netAmount);
  }

  public int getVatAmount() {
    return wholeKronaTruncated(vatAmount);
  }

  public int getVatPercent() {
    return vatPercent;
  }

  public int getTotalAmount() {
    return wholeKronaTruncated(totalAmount);
  }

  public int getQuantity() {
    return quantity <= 0 ? 1 : quantity;
  }

  public int getOrdinaryPrice() {
    return wholeKronaTruncated(ordinaryPrice);
  }

  public int getDiscountAmount() {
    return wholeKronaTruncated(discountAmount);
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

  public void setAmounts(int netAmount, int vatAmount, int totalAmount) {
    setAmountsMinor(
        toMinorUnits(netAmount, "netAmount"),
        toMinorUnits(vatAmount, "vatAmount"),
        toMinorUnits(totalAmount, "totalAmount")
    );
  }

  public void setAmountsMinor(long netAmountMinor, long vatAmountMinor, long totalAmountMinor) {
    if (Math.addExact(netAmountMinor, vatAmountMinor) != totalAmountMinor) {
      throw new IllegalArgumentException("Invoice total must equal net amount plus VAT amount.");
    }

    boolean hasPositiveAmount = netAmountMinor > 0L || vatAmountMinor > 0L || totalAmountMinor > 0L;
    boolean hasNegativeAmount = netAmountMinor < 0L || vatAmountMinor < 0L || totalAmountMinor < 0L;
    if (hasPositiveAmount && hasNegativeAmount) {
      throw new IllegalArgumentException("Invoice amounts must not mix positive and negative values.");
    }

    this.netAmountMinor = netAmountMinor;
    this.vatAmountMinor = vatAmountMinor;
    this.totalAmountMinor = totalAmountMinor;
    this.netAmount = fromMinorUnits(netAmountMinor);
    this.vatAmount = fromMinorUnits(vatAmountMinor);
    this.totalAmount = fromMinorUnits(totalAmountMinor);
  }

  public String getStripeCheckoutSessionId() {
    return stripeCheckoutSessionId;
  }

  public void setStripeCheckoutSessionId(String stripeCheckoutSessionId) {
    this.stripeCheckoutSessionId = stripeCheckoutSessionId;
  }

  private void calculateAmounts(Product product) {
    int invoiceQuantity = getQuantity();
    long productPriceMinor = product.getPriceMinorValue();
    long effectivePriceMinor = product.getEffectivePriceMinor();
    if (productPriceMinor < 0L || effectivePriceMinor < 0L) {
      throw new IllegalArgumentException("Invoice prices must not be negative.");
    }
    this.ordinaryPriceMinor = Math.multiplyExact(productPriceMinor, invoiceQuantity);
    this.netAmountMinor = Math.multiplyExact(effectivePriceMinor, invoiceQuantity);
    this.discountAmountMinor = Math.max(this.ordinaryPriceMinor - this.netAmountMinor, 0L);
    this.ordinaryPrice = fromMinorUnits(this.ordinaryPriceMinor);
    this.discountAmount = fromMinorUnits(this.discountAmountMinor);
    this.discountLabel = product.getDiscountLabel();
    if (!se.cloudshop.product.VatRate.isSupported(product.getVatPercent())) {
      throw new IllegalArgumentException("Unsupported invoice VAT rate.");
    }
    this.vatPercent = product.getVatPercent();
    this.vatAmountMinor = BigDecimal.valueOf(this.netAmountMinor)
        .multiply(BigDecimal.valueOf(this.vatPercent))
        .divide(BigDecimal.valueOf(100L), 0, RoundingMode.HALF_UP)
        .longValueExact();
    this.totalAmountMinor = Math.addExact(this.netAmountMinor, this.vatAmountMinor);
    this.netAmount = fromMinorUnits(this.netAmountMinor);
    this.vatAmount = fromMinorUnits(this.vatAmountMinor);
    this.totalAmount = fromMinorUnits(this.totalAmountMinor);
  }

  private static BigDecimal fromMinorUnits(long amountMinor) {
    return BigDecimal.valueOf(amountMinor, 2);
  }

  private static long toMinorUnits(BigDecimal amount) {
    if (amount == null) {
      return 0L;
    }
    return amount.movePointRight(2).longValueExact();
  }

  private static int wholeKronaTruncated(BigDecimal amount) {
    if (amount == null) {
      return 0;
    }
    return amount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  private static long toMinorUnits(int amount, String field) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Invoice " + field + " is outside the supported money range.", exception);
    }
  }

  private long netAmountMinorValue() {
    return minorValue(netAmountMinor, netAmount);
  }

  private long vatAmountMinorValue() {
    return minorValue(vatAmountMinor, vatAmount);
  }

  private long totalAmountMinorValue() {
    return minorValue(totalAmountMinor, totalAmount);
  }

  private long paidAmountMinorValue() {
    return minorValue(paidAmountMinor, paidAmount);
  }

  private long refundedAmountMinorValue() {
    return minorValue(refundedAmountMinor, refundedAmount);
  }

  private static long minorValue(Long shadow, BigDecimal amount) {
    return shadow == null ? toMinorUnits(amount) : shadow;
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
    if (netAmountMinor == null) netAmountMinor = toMinorUnits(netAmount);
    if (vatAmountMinor == null) vatAmountMinor = toMinorUnits(vatAmount);
    if (totalAmountMinor == null) totalAmountMinor = toMinorUnits(totalAmount);
    if (paidAmountMinor == null) paidAmountMinor = toMinorUnits(paidAmount);
    if (refundedAmountMinor == null) refundedAmountMinor = toMinorUnits(refundedAmount);
    if (ordinaryPriceMinor == null) ordinaryPriceMinor = toMinorUnits(ordinaryPrice);
    if (discountAmountMinor == null) discountAmountMinor = toMinorUnits(discountAmount);
    validateMinorUnitShadow();
  }

  @PreUpdate
  void validateMinorUnitsBeforeUpdate() {
    validateMinorUnitShadow();
  }

  private static boolean matches(Long shadow, BigDecimal amount) {
    if (shadow == null || amount == null) {
      return false;
    }
    if (amount.stripTrailingZeros().scale() > 2) {
      return false;
    }
    return amount.compareTo(fromMinorUnits(shadow)) == 0;
  }

  private int normalizeQuantity(int quantity) {
    return quantity <= 0 ? 1 : quantity;
  }

  private String normalizePaymentReference(String reference) {
    return reference == null ? "" : reference.trim().toLowerCase();
  }
}
