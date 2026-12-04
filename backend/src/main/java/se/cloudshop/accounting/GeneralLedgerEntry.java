package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GeneralLedgerEntry(
    Long journalEntryId,
    LocalDate voucherDate,
    String voucherNumber,
    String accountNumber,
    String accountName,
    String description,
    String sourceType,
    String sourceReference,
    String evidenceStatus,
    String evidenceHash,
    String correctionOfVoucherNumber,
    BigDecimal debit,
    BigDecimal credit,
    BigDecimal balance,
    String integrityHash
) {
}
