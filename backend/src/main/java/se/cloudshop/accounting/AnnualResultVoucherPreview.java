package se.cloudshop.accounting;

import java.time.LocalDate;

public record AnnualResultVoucherPreview(
    int year,
    LocalDate periodFrom,
    LocalDate periodTo,
    LocalDate voucherDate,
    String companyType,
    String resultAccountNumber,
    String resultAccountName,
    int result,
    String debitAccountNumber,
    String creditAccountNumber,
    int amount,
    boolean alreadyBooked,
    long resultMinor,
    long amountMinor
) {
  public AnnualResultVoucherPreview(
      int year,
      LocalDate periodFrom,
      LocalDate periodTo,
      LocalDate voucherDate,
      String companyType,
      String resultAccountNumber,
      String resultAccountName,
      int result,
      String debitAccountNumber,
      String creditAccountNumber,
      int amount,
      boolean alreadyBooked
  ) {
    this(year, periodFrom, periodTo, voucherDate, companyType, resultAccountNumber, resultAccountName,
        result, debitAccountNumber, creditAccountNumber, amount, alreadyBooked,
        Math.multiplyExact((long) result, 100L),
        Math.multiplyExact((long) amount, 100L));
  }
}
