package se.cloudshop.order;

import java.time.LocalDate;
import java.util.List;

public record ReceivablesAgingReport(
    LocalDate asOf,
    int invoiceCount,
    java.math.BigDecimal totalOutstanding,
    java.math.BigDecimal notDueOutstanding,
    java.math.BigDecimal overdueOutstanding,
    java.math.BigDecimal dueSoonOutstanding,
    java.math.BigDecimal noDueDateOutstanding,
    List<ReceivablesAgingBucket> buckets,
    List<ReceivablesAgingInvoice> invoices
) {
}
