package se.cloudshop.accounting;

public record AccountSignControlLine(
    String accountNumber,
    String accountName,
    String expectedNature,
    int balance,
    String severity,
    String status,
    boolean blocking,
    String message,
    long balanceMinor
) {
  public AccountSignControlLine(
      String accountNumber,
      String accountName,
      String expectedNature,
      int balance,
      String severity,
      String status,
      boolean blocking,
      String message
  ) {
    this(accountNumber, accountName, expectedNature, balance, severity, status, blocking, message,
        Math.multiplyExact((long) balance, 100L));
  }
}
