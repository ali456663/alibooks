package se.cloudshop.card;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateCardPurchaseRequest(
    LocalDate purchaseDate,
    String merchantName,
    String cardHolder,
    String cardLast4,
    String reference,
    BigDecimal totalAmount,
    BigDecimal vatAmount,
    String category,
    String clearingAccount
) {
  public CreateCardPurchaseRequest(LocalDate purchaseDate, String merchantName, String cardHolder, String cardLast4,
      String reference, int totalAmount, int vatAmount, String category, String clearingAccount) {
    this(purchaseDate, merchantName, cardHolder, cardLast4, reference, BigDecimal.valueOf(totalAmount),
        BigDecimal.valueOf(vatAmount), category, clearingAccount);
  }
}
