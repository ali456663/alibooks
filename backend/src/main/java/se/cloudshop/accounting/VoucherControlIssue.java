package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VoucherControlIssue(
    String severity,
    String issueType,
    String voucherNumber,
    String voucherSeries,
    Integer expectedNumber,
    Integer actualNumber,
    LocalDate voucherDate,
    BigDecimal debit,
    BigDecimal credit,
    String message
) {
}
