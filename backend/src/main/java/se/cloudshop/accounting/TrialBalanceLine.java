package se.cloudshop.accounting;

import java.math.BigDecimal;
public record TrialBalanceLine(
    String accountNumber,
    String accountName,
    BigDecimal openingDebit,
    BigDecimal openingCredit,
    BigDecimal periodDebit,
    BigDecimal periodCredit,
    BigDecimal closingDebit,
    BigDecimal closingCredit
) {
}
