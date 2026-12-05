package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.util.List;

public record GeneralLedgerAccount(
    String accountNumber,
    String accountName,
    BigDecimal openingBalance,
    BigDecimal periodDebit,
    BigDecimal periodCredit,
    BigDecimal closingBalance,
    List<GeneralLedgerEntry> entries
) {
}
