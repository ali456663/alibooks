package se.cloudshop.order;

import java.time.LocalDate;

public record ReceivablesAgingBucket(
    String key,
    String title,
    int invoiceCount,
    java.math.BigDecimal totalRemaining,
    LocalDate oldestDueDate
) {
}
