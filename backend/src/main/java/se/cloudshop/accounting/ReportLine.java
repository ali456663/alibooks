package se.cloudshop.accounting;

import java.math.BigDecimal;
public record ReportLine(
    String accountNumber,
    String accountName,
    BigDecimal amount
) {
}

