package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AnnualResultVoucherPreview(
    int year,
    LocalDate periodFrom,
    LocalDate periodTo,
    LocalDate voucherDate,
    String companyType,
    String resultAccountNumber,
    String resultAccountName,
    BigDecimal result,
    String debitAccountNumber,
    String creditAccountNumber,
    BigDecimal amount,
    boolean alreadyBooked
) {
}
