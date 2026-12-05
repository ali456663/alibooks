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
    java.math.BigDecimal totalAmount,
    java.math.BigDecimal paidAmount,
    java.math.BigDecimal remainingAmount,
    long daysOverdue,
    String bucketKey,
    String bucketTitle,
    boolean reminderRecommended
) {
}
