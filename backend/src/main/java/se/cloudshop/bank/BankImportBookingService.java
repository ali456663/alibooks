package se.cloudshop.bank;

import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import se.cloudshop.money.RequestMoney;
import se.cloudshop.accounting.AccountingService;
import se.cloudshop.accounting.JournalEntry;
import se.cloudshop.audit.AuditService;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class BankImportBookingService {
  private final BankReconciliationEntryRepository rows;
  private final AccountingService accounting;
  private final AuditService audit;

  // Same ceiling as before (Integer.MAX_VALUE kronor), now counted in ore.
  private static final long MAX_AMOUNT_MINOR = Integer.MAX_VALUE * 100L;

  public BankImportBookingService(BankReconciliationEntryRepository rows, AccountingService accounting, AuditService audit) {
    this.rows = rows;
    this.accounting = accounting;
    this.audit = audit;
  }

  /** amountMinor is the booking's signed amount in ore; the bank row must hold exactly the same. */
  public void reserve(BankImportRow row, LocalDate date, long amountMinor) {
    validate(row);
    if (!row.date().equals(date) || row.amountMinor() != amountMinor) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bank date and full amount must match the booking.");
    }
    // Hold through accounting, history and audit commit. Colliding hashes only serialize extra work.
    rows.lockBankRow(row.bankRowId());
    if (rows.existsByBankRowId(row.bankRowId())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Bank row already exists. Review persisted history before retrying.");
    }
  }

  public BankReconciliationEntry record(BankImportRow row, String type, String label, JournalEntry journalEntry, String authorization) {
    return save(row, type, "booked", label, journalEntry, authorization);
  }

  public BankReconciliationEntry skip(BankImportRow row, String authorization) {
    validate(row);
    reserve(row, row.date(), row.amountMinor());
    accounting.requireUnlockedAccountingDate(row.date());
    return save(row, row.amountMinor() < 0 ? "outgoing" : "incoming", "skipped", "Skipped", null, authorization);
  }

  public long removeSkipped(String bankRowId) {
    rows.lockBankRow(bankRowId);
    for (BankReconciliationEntry row : rows.findAllByBankRowId(bankRowId)) {
      if ("skipped".equals(row.getStatus())) {
        if (row.getBankDate() == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "Undated legacy row requires review.");
        accounting.requireUnlockedAccountingDate(row.getBankDate());
      }
    }
    return rows.deleteByBankRowIdAndStatus(bankRowId, "skipped");
  }

  private BankReconciliationEntry save(BankImportRow row, String type, String status, String label, JournalEntry journalEntry, String authorization) {
    BankReconciliationEntry entry = new BankReconciliationEntry(new CreateBankReconciliationEntryRequest(
        row.bankRowId(), row.date(), row.description(), row.reference(), row.amount(), type, status, label));
    if ("booked".equals(status)) entry.linkJournalEntry(journalEntry);
    BankReconciliationEntry saved = rows.save(entry);
    audit.record("bank", "bank_reconciliation_entry", saved.getId(), "bank_reconciliation_entry_created",
        saved.getBankRowId(), "Bank reconciliation entry created." + RequestMoney.exactNote(saved.getAmountMinorValue()),
        RequestMoney.auditKronor(saved.getAmountMinorValue()), authorization);
    return saved;
  }

  private void validate(BankImportRow row) {
    if (row == null || row.date() == null || row.amount() == null || row.amountMinor() == 0
        || Math.abs(row.amountMinor()) > MAX_AMOUNT_MINOR
        || row.bankRowId() == null || !row.bankRowId().matches("[A-Za-z0-9_-]{1,120}")
        || (row.description() != null && row.description().length() > 255)
        || (row.reference() != null && row.reference().length() > 255)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid bank row id, date, nonzero SEK amount with at most two decimals and bounded text are required.");
    }
  }
}
