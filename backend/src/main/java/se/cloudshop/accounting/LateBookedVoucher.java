package se.cloudshop.accounting;

import java.time.LocalDate;

public record LateBookedVoucher(
    String voucherNumber,
    LocalDate voucherDate,
    LocalDate bookedDate,
    int lagDays,
    java.math.BigDecimal debit,
    java.math.BigDecimal credit,
    String description
) {
}
