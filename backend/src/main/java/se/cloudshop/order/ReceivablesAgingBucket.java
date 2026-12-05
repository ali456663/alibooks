package se.cloudshop.order;

import java.time.LocalDate;

public record ReceivablesAgingBucket(
    String key,
    String title,
    int invoiceCount,
    int totalRemaining,
    LocalDate oldestDueDate,
    long totalRemainingMinor
) {
  public ReceivablesAgingBucket(String key, String title, int invoiceCount, int totalRemaining, LocalDate oldestDueDate) {
    this(key, title, invoiceCount, totalRemaining, oldestDueDate, Math.multiplyExact((long) totalRemaining, 100L));
  }
}
