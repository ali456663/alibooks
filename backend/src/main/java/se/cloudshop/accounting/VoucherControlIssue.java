package se.cloudshop.accounting;

import java.time.LocalDate;

public record VoucherControlIssue(
    String severity,
    String issueType,
    String voucherNumber,
    String voucherSeries,
    Integer expectedNumber,
    Integer actualNumber,
    LocalDate voucherDate,
    int debit,
    int credit,
    String message,
    long debitMinor,
    long creditMinor
) {
  public VoucherControlIssue(
      String severity,
      String issueType,
      String voucherNumber,
      String voucherSeries,
      Integer expectedNumber,
      Integer actualNumber,
      LocalDate voucherDate,
      int debit,
      int credit,
      String message
  ) {
    this(severity, issueType, voucherNumber, voucherSeries, expectedNumber, actualNumber,
        voucherDate, debit, credit, message, Math.multiplyExact((long) debit, 100L), Math.multiplyExact((long) credit, 100L));
  }
}
