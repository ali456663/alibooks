package se.cloudshop.accounting;

import java.math.BigDecimal;
public record AccountSignControlLine(
    String accountNumber,
    String accountName,
    String expectedNature,
    BigDecimal balance,
    String severity,
    String status,
    boolean blocking,
    String message
) {
}
