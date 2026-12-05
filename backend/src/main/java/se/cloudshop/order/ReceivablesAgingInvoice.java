package se.cloudshop.order;

import java.time.LocalDate;

public record ReceivablesAgingInvoice(
    Long invoiceId,
    String invoiceNumber,
    String customerName,
    String customerEmail,
    LocalDate invoiceDate,
    LocalDate dueDate,
    String status,
    int totalAmount,
    int paidAmount,
    int remainingAmount,
    long daysOverdue,
    String bucketKey,
    String bucketTitle,
    boolean reminderRecommended,
    long totalAmountMinor,
    long paidAmountMinor,
    long remainingAmountMinor
) {
  public ReceivablesAgingInvoice(
      Long invoiceId,
      String invoiceNumber,
      String customerName,
      String customerEmail,
      LocalDate invoiceDate,
      LocalDate dueDate,
      String status,
      int totalAmount,
      int paidAmount,
      int remainingAmount,
      long daysOverdue,
      String bucketKey,
      String bucketTitle,
      boolean reminderRecommended
  ) {
    this(
        invoiceId, invoiceNumber, customerName, customerEmail, invoiceDate, dueDate, status,
        totalAmount, paidAmount, remainingAmount, daysOverdue, bucketKey, bucketTitle, reminderRecommended,
        Math.multiplyExact((long) totalAmount, 100L),
        Math.multiplyExact((long) paidAmount, 100L),
        Math.multiplyExact((long) remainingAmount, 100L)
    );
  }
}
