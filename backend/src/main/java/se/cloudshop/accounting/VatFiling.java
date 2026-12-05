package se.cloudshop.accounting;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "vat_filings")
public class VatFiling {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private LocalDate periodFrom;
  private LocalDate periodTo;
  @Column(precision = 19, scale = 2)
  private BigDecimal outputVat = BigDecimal.ZERO.setScale(2);
  @Column(precision = 19, scale = 2)
  private BigDecimal inputVat = BigDecimal.ZERO.setScale(2);
  @Column(precision = 19, scale = 2)
  private BigDecimal vatToPay = BigDecimal.ZERO.setScale(2);
  @Column(name = "output_vat_minor")
  private Long outputVatMinor;
  @Column(name = "input_vat_minor")
  private Long inputVatMinor;
  @Column(name = "vat_to_pay_minor")
  private Long vatToPayMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String status;
  private String submissionReference;
  private String paymentReference;
  @Column(length = 1000)
  private String note;
  private Instant submittedAt;
  private Instant paidAt;
  private Instant createdAt;
  private Instant updatedAt;

  public VatFiling() {
  }

  public VatFiling(VatReport report, CreateVatFilingRequest request, String normalizedStatus) {
    this.periodFrom = report.periodFrom();
    this.periodTo = report.periodTo();
    this.outputVatMinor = toMinorUnits(report.outputVat());
    this.inputVatMinor = toMinorUnits(report.inputVat());
    this.vatToPayMinor = toMinorUnits(report.vatToPay());
    this.outputVat = BigDecimal.valueOf(this.outputVatMinor, 2);
    this.inputVat = BigDecimal.valueOf(this.inputVatMinor, 2);
    this.vatToPay = BigDecimal.valueOf(this.vatToPayMinor, 2);
    this.status = normalizedStatus;
    this.submissionReference = clean(request.submissionReference());
    this.paymentReference = clean(request.paymentReference());
    this.note = clean(request.note());
    this.createdAt = Instant.now();
    applyStatusTimestamps(normalizedStatus);
    this.updatedAt = Instant.now();
  }

  @PostLoad
  private void validateMinorUnitShadow() {
    if (outputVatMinor != null && !matchesMinor(outputVat, outputVatMinor)) {
      throw new IllegalStateException("VAT output shadow does not match the filing amount.");
    }
    if (inputVatMinor != null && !matchesMinor(inputVat, inputVatMinor)) {
      throw new IllegalStateException("VAT input shadow does not match the filing amount.");
    }
    if (vatToPayMinor != null && !matchesMinor(vatToPay, vatToPayMinor)) {
      throw new IllegalStateException("VAT payable shadow does not match the filing amount.");
    }
    synchronizeMinorUnits();
  }

  @PrePersist
  @PreUpdate
  private void synchronizeMinorUnits() {
    if (outputVatMinor == null) outputVatMinor = toMinorUnits(outputVat);
    if (inputVatMinor == null) inputVatMinor = toMinorUnits(inputVat);
    if (vatToPayMinor == null) vatToPayMinor = toMinorUnits(vatToPay);
    outputVat = BigDecimal.valueOf(outputVatMinor, 2);
    inputVat = BigDecimal.valueOf(inputVatMinor, 2);
    vatToPay = BigDecimal.valueOf(vatToPayMinor, 2);
  }

  public Long getId() {
    return id;
  }

  public LocalDate getPeriodFrom() {
    return periodFrom;
  }

  public LocalDate getPeriodTo() {
    return periodTo;
  }

  public int getOutputVat() {
    return wholeKronaTruncated(outputVat);
  }

  public int getInputVat() {
    return wholeKronaTruncated(inputVat);
  }

  public int getVatToPay() {
    return wholeKronaTruncated(vatToPay);
  }

  private static boolean matchesMinor(BigDecimal amount, long minor) {
    return amount != null && amount.stripTrailingZeros().scale() <= 2 && amount.compareTo(BigDecimal.valueOf(minor, 2)) == 0;
  }

  private static long toMinorUnits(BigDecimal amount) {
    return amount == null ? 0L : amount.movePointRight(2).longValueExact();
  }

  private static int wholeKronaTruncated(BigDecimal amount) {
    return amount == null ? 0 : amount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public Long getOutputVatMinor() {
    return outputVatMinor;
  }

  public Long getInputVatMinor() {
    return inputVatMinor;
  }

  public Long getVatToPayMinor() {
    return vatToPayMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public String getStatus() {
    return status;
  }

  public String getSubmissionReference() {
    return submissionReference;
  }

  public String getPaymentReference() {
    return paymentReference;
  }

  public String getNote() {
    return note;
  }

  public Instant getSubmittedAt() {
    return submittedAt;
  }

  public Instant getPaidAt() {
    return paidAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void updateStatus(UpdateVatFilingStatusRequest request, String normalizedStatus) {
    this.status = normalizedStatus;
    if (request.submissionReference() != null) {
      this.submissionReference = clean(request.submissionReference());
    }
    if (request.paymentReference() != null) {
      this.paymentReference = clean(request.paymentReference());
    }
    if (request.note() != null) {
      this.note = clean(request.note());
    }
    applyStatusTimestamps(normalizedStatus);
    this.updatedAt = Instant.now();
  }

  private void applyStatusTimestamps(String normalizedStatus) {
    Instant now = Instant.now();
    if ("SUBMITTED".equals(normalizedStatus) || "PAID".equals(normalizedStatus)) {
      if (submittedAt == null) {
        submittedAt = now;
      }
    }
    if ("PAID".equals(normalizedStatus) && paidAt == null) {
      paidAt = now;
    }
  }

  private String clean(String value) {
    return value == null ? "" : value.trim();
  }

  private long toMinorUnits(int amount) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("VAT filing amount is outside the supported minor-unit range.", exception);
    }
  }
}
