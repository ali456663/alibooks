package se.cloudshop.accounting;

import java.time.LocalDate;

public record JournalIntegrityLine(
    int sequenceNumber,
    Long journalEntryId,
    LocalDate voucherDate,
    String voucherNumber,
    String accountNumber,
    String accountName,
    String description,
    int debit,
    int credit,
    String sourceType,
    String sourceReference,
    String evidenceStatus,
    String evidenceHash,
    String rowHash,
    String previousChainHash,
    String chainHash,
    long debitMinor,
    long creditMinor
) {
  public JournalIntegrityLine(
      int sequenceNumber,
      Long journalEntryId,
      LocalDate voucherDate,
      String voucherNumber,
      String accountNumber,
      String accountName,
      String description,
      int debit,
      int credit,
      String sourceType,
      String sourceReference,
      String evidenceStatus,
      String evidenceHash,
      String rowHash,
      String previousChainHash,
      String chainHash
  ) {
    this(sequenceNumber, journalEntryId, voucherDate, voucherNumber, accountNumber, accountName, description,
        debit, credit, sourceType, sourceReference, evidenceStatus, evidenceHash, rowHash, previousChainHash, chainHash,
        Math.multiplyExact((long) debit, 100L), Math.multiplyExact((long) credit, 100L));
  }
}
