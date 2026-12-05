package se.cloudshop.accounting;

public record CreateManualJournalEntryLineRequest(
    String accountNumber,
    int debit,
    int credit,
    Long debitMinor,
    Long creditMinor
) {
  public CreateManualJournalEntryLineRequest(String accountNumber, int debit, int credit) {
    this(accountNumber, debit, credit, null, null);
  }

  public long resolvedDebitMinor() {
    if (debitMinor != null) {
      return debitMinor;
    }
    return Math.multiplyExact((long) debit, 100L);
  }

  public long resolvedCreditMinor() {
    if (creditMinor != null) {
      return creditMinor;
    }
    return Math.multiplyExact((long) credit, 100L);
  }
}
