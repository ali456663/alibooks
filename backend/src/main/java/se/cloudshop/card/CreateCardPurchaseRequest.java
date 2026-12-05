package se.cloudshop.card;

import java.time.LocalDate;

public record CreateCardPurchaseRequest(
    LocalDate purchaseDate,
    String merchantName,
    String cardHolder,
    String cardLast4,
    String reference,
    int totalAmount,
    int vatAmount,
    Long totalAmountMinor,
    Long vatAmountMinor,
    String category,
    String clearingAccount
) {
  public CreateCardPurchaseRequest(
      LocalDate purchaseDate,
      String merchantName,
      String cardHolder,
      String cardLast4,
      String reference,
      int totalAmount,
      int vatAmount,
      String category,
      String clearingAccount
  ) {
    this(purchaseDate, merchantName, cardHolder, cardLast4, reference, totalAmount, vatAmount, null, null, category, clearingAccount);
  }

  public long resolvedTotalAmountMinor() {
    return totalAmountMinor != null ? totalAmountMinor : Math.multiplyExact((long) totalAmount, 100L);
  }

  public long resolvedVatAmountMinor() {
    return vatAmountMinor != null ? vatAmountMinor : Math.multiplyExact((long) vatAmount, 100L);
  }
}
