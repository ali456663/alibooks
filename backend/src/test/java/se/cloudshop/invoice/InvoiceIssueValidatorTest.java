package se.cloudshop.invoice;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import se.cloudshop.order.Order;

class InvoiceIssueValidatorTest {

  @Test
  void issuesInvoiceWhoseVatAndTotalHaveOre() {
    Order invoice = invoiceWithCompleteSnapshot();
    when(invoice.vatAmountMinorValue()).thenReturn(1_232L);
    when(invoice.totalAmountMinorValue()).thenReturn(6_160L);

    assertThatCode(() -> InvoiceIssueValidator.requireIssuable(invoice)).doesNotThrowAnyException();
  }

  @Test
  void buyerAddressRuleUsesTheExactOreTotal() {
    Order invoice = invoiceWithCompleteSnapshot();
    when(invoice.vatAmountMinorValue()).thenReturn(0L);
    when(invoice.totalAmountMinorValue()).thenReturn(400_001L);
    when(invoice.getDocumentSnapshot()).thenReturn(snapshotWithoutBuyerAddress());

    assertThatThrownBy(() -> InvoiceIssueValidator.requireIssuable(invoice))
        .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
          org.assertj.core.api.Assertions.assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
          org.assertj.core.api.Assertions.assertThat(exception.getReason()).contains("over 4,000 SEK");
        });
  }

  @Test
  void refusesIssuanceOfZeroTotalInvoice() {
    Order invoice = invoiceWithCompleteSnapshot();
    when(invoice.vatAmountMinorValue()).thenReturn(0L);
    when(invoice.totalAmountMinorValue()).thenReturn(0L);

    assertThatThrownBy(() -> InvoiceIssueValidator.requireIssuable(invoice))
        .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
          org.assertj.core.api.Assertions.assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
          org.assertj.core.api.Assertions.assertThat(exception.getReason()).contains("greater than zero");
        });
  }

  private InvoiceDocumentSnapshot snapshotWithoutBuyerAddress() {
    return new InvoiceDocumentSnapshot(3, "Customer", "customer@example.invalid", "", "", "0700000000", "", "",
        "Consulting", "AliBooks", "Issuer Street 1", "111 22", "Stockholm", "556000-0000", "SE556000000001",
        "issuer@example.invalid", "", "", "", false, null);
  }

  private Order invoiceWithCompleteSnapshot() {
    Order invoice = mock(Order.class);
    when(invoice.getDocumentSnapshot()).thenReturn(new InvoiceDocumentSnapshot(
        3,
        "Customer",
        "customer@example.invalid",
        "",
        "Street 1",
        "0700000000",
        "111 22",
        "Stockholm",
        "Consulting",
        "AliBooks",
        "Issuer Street 1",
        "111 22",
        "Stockholm",
        "556000-0000",
        "SE556000000001",
        "issuer@example.invalid",
        "",
        "",
        "",
        false,
        null
    ));
    return invoice;
  }
}
