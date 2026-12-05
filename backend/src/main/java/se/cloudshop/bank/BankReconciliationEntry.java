package se.cloudshop.bank;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.OneToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ForeignKey;
import com.fasterxml.jackson.annotation.JsonIgnore;
import se.cloudshop.accounting.JournalEntry;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "bank_reconciliation_entries")
public class BankReconciliationEntry {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String bankRowId;
  private LocalDate bankDate;
  private String description;
  private String reference;
  @Column(name = "amount", precision = 19, scale = 2)
  private java.math.BigDecimal amount;
  @Column(name = "amount_minor")
  private Long amountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String entryType;
  private String status;
  private String matchLabel;
  private Instant bookedAt;

  @JsonIgnore
  @OneToOne
  @JoinColumn(name = "journal_entry_id", unique = true,
      foreignKey = @ForeignKey(name = "fk_bank_reconciliation_journal"))
  private JournalEntry journalEntry;

  public Long getJournalEntryId() {
    return journalEntry == null ? null : journalEntry.getId();
  }

  public void linkJournalEntry(JournalEntry entry) {
    if (journalEntry != null || !"booked".equals(status) || entry == null || entry.getId() == null
        || !"1930".equals(entry.getAccountNumber()) || bankDate == null
        || !bankDate.equals(entry.getVoucherDate()) || getAmountMinorValue() == 0
        || signedMinorMovement(entry) != getAmountMinorValue()) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT, "Bank row must match one unlinked journal entry on 1930 with the same date and signed amount.");
    }
    journalEntry = entry;
  }

  public BankReconciliationEntry() {
  }

  public BankReconciliationEntry(CreateBankReconciliationEntryRequest request) {
    if (request == null) {
      throw new IllegalArgumentException("Bank reconciliation entry request is required.");
    }
    this.bankRowId = clean(request.bankRowId());
    // Never invent today's date for an imported bank row. An undated row must remain
    // visible as an exception so it cannot silently enter the wrong closing period.
    this.bankDate = request.date();
    this.description = clean(request.description());
    this.reference = clean(request.reference());
    this.amountMinor = toMinorUnits(request.amount());
    this.amount = java.math.BigDecimal.valueOf(this.amountMinor, 2);
    this.entryType = clean(request.type());
    this.status = clean(request.status()).isBlank() ? "booked" : clean(request.status());
    this.matchLabel = clean(request.matchLabel());
    this.bookedAt = Instant.now();
  }

  public Long getId() {
    return id;
  }

  public String getBankRowId() {
    return bankRowId;
  }

  public LocalDate getDate() {
    return bankDate;
  }

  public LocalDate getBankDate() {
    return bankDate;
  }

  public String getDescription() {
    return description;
  }

  public String getReference() {
    return reference;
  }

  /** Signed kronor with two decimals; negative is money out of the bank account. */
  public java.math.BigDecimal getAmount() {
    return amount;
  }

  public Long getAmountMinor() {
    return amountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  @JsonIgnore
  public long getAmountMinorValue() {
    if (amountMinor == null) {
      return toMinorUnits(amount);
    }
    // Both forms are stored; if they disagree neither can be trusted for reconciliation.
    if (amount != null && toMinorUnits(amount) != amountMinor) {
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
          "Bank row amount has contradicting kronor and ore values. Run the money verifier before continuing.");
    }
    return amountMinor;
  }

  public String getType() {
    return entryType;
  }

  public String getEntryType() {
    return entryType;
  }

  public String getStatus() {
    return status;
  }

  public String getMatchLabel() {
    return matchLabel;
  }

  public Instant getBookedAt() {
    return bookedAt;
  }

  /** Only an absent shadow is filled; a contradiction is never repaired here. */
  @PostLoad
  void synchronizeMinorUnitShadowFromLegacy() {
    if (amountMinor == null && amount != null) {
      amountMinor = toMinorUnits(amount);
    }
  }

  @PrePersist
  @PreUpdate
  void synchronizeMinorUnits() {
    amountMinor = toMinorUnits(amount);
  }

  private String clean(String value) {
    return value == null ? "" : value.trim();
  }

  // Exact: more than two decimals or a value outside the long range is refused, never rounded.
  private static long toMinorUnits(java.math.BigDecimal amount) {
    if (amount == null) {
      throw new IllegalArgumentException("Bank amount is required.");
    }
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Bank amount must be a whole number of ore within the supported range.", exception);
    }
  }

  private long signedMinorMovement(JournalEntry entry) {
    return Math.subtractExact(entry.getDebitMinorValue(), entry.getCreditMinorValue());
  }
}
