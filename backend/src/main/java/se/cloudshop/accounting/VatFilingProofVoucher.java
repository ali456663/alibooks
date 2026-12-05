package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** debit and credit are the voucher's exact totals in kronor with ore. */
public record VatFilingProofVoucher(
    String voucherNumber,
    LocalDate voucherDate,
    String description,
    BigDecimal debit,
    BigDecimal credit
) {
  public VatFilingProofVoucher(String voucherNumber, LocalDate voucherDate, String description, int debit, int credit) {
    this(voucherNumber, voucherDate, description, BigDecimal.valueOf(debit), BigDecimal.valueOf(credit));
  }
}
