package se.cloudshop.invoice;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import se.cloudshop.order.Order;

public final class InvoiceIssueValidator {
  private InvoiceIssueValidator() {
  }

  public static void requireIssuable(Order invoice) {
    InvoiceDocumentSnapshot snapshot = invoice.getDocumentSnapshot();
    if (snapshot == null || blank(snapshot.issuerName()) || blank(snapshot.issuerAddress())
        || blank(snapshot.issuerPostalCode()) || blank(snapshot.issuerCity())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "Complete the seller name and registered address in Settings before issuing an invoice.");
    }
    long vatAmountMinor = invoice.vatAmountMinorValue();
    if (vatAmountMinor != 0L && blank(snapshot.vatRegistrationNumber())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "Add the seller VAT registration number in Settings before issuing an invoice with VAT.");
    }
    if (blank(snapshot.productName())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "Add a clear product or service description before issuing the invoice.");
    }
    long totalAmountMinor = invoice.totalAmountMinorValue();
    if (totalAmountMinor <= 0L) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "Invoice total must be greater than zero before issuance.");
    }
    if (totalAmountMinor > 400_000L
        && (blank(snapshot.customerName()) || blank(snapshot.address())
            || blank(snapshot.postalCode()) || blank(snapshot.city()))) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "Invoices over 4,000 SEK require the buyer's full name and address before issuance.");
    }
  }

  private static boolean blank(String value) {
    return value == null || value.isBlank();
  }
}
