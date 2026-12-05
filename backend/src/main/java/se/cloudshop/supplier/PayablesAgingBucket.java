package se.cloudshop.supplier;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PayablesAgingBucket(
    String key,
    String title,
    int invoiceCount,
    BigDecimal totalRemaining,
    LocalDate oldestDueDate
) {
}
