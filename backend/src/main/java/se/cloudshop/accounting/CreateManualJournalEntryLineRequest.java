package se.cloudshop.accounting;

import java.math.BigDecimal;

/** debit and credit are in kronor with at most two decimals (ore); a missing side counts as zero. */
public record CreateManualJournalEntryLineRequest(
    String accountNumber,
    BigDecimal debit,
    BigDecimal credit
) {
  public CreateManualJournalEntryLineRequest(String accountNumber, int debit, int credit) {
    this(accountNumber, BigDecimal.valueOf(debit), BigDecimal.valueOf(credit));
  }
}
