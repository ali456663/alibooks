package se.cloudshop.order;

import java.time.LocalDate;
import java.util.List;

public record ReceivablesAgingReport(
    LocalDate asOf,
    int invoiceCount,
    int totalOutstanding,
    int notDueOutstanding,
    int overdueOutstanding,
    int dueSoonOutstanding,
    int noDueDateOutstanding,
    List<ReceivablesAgingBucket> buckets,
    List<ReceivablesAgingInvoice> invoices,
    long totalOutstandingMinor,
    long notDueOutstandingMinor,
    long overdueOutstandingMinor,
    long dueSoonOutstandingMinor,
    long noDueDateOutstandingMinor
) {
  public ReceivablesAgingReport(
      LocalDate asOf,
      int invoiceCount,
      int totalOutstanding,
      int notDueOutstanding,
      int overdueOutstanding,
      int dueSoonOutstanding,
      int noDueDateOutstanding,
      List<ReceivablesAgingBucket> buckets,
      List<ReceivablesAgingInvoice> invoices
  ) {
    this(
        asOf, invoiceCount, totalOutstanding, notDueOutstanding, overdueOutstanding,
        dueSoonOutstanding, noDueDateOutstanding, buckets, invoices,
        Math.multiplyExact((long) totalOutstanding, 100L),
        Math.multiplyExact((long) notDueOutstanding, 100L),
        Math.multiplyExact((long) overdueOutstanding, 100L),
        Math.multiplyExact((long) dueSoonOutstanding, 100L),
        Math.multiplyExact((long) noDueDateOutstanding, 100L)
    );
  }
}
