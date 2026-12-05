package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record TrialBalanceReport(
    LocalDate periodFrom,
    LocalDate periodTo,
    List<TrialBalanceLine> lines,
    BigDecimal openingDebitTotal,
    BigDecimal openingCreditTotal,
    BigDecimal periodDebitTotal,
    BigDecimal periodCreditTotal,
    BigDecimal closingDebitTotal,
    BigDecimal closingCreditTotal,
    BigDecimal difference
) {
}
